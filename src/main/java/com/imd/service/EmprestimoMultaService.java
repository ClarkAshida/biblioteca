package com.imd.service;

import com.imd.enums.*;
import com.imd.exception.*;
import com.imd.infraestrutura.banco.Banco;
import com.imd.model.acervo.*;
import com.imd.model.emprestimo.*;
import com.imd.model.reserva.ReservaMaterial;
import com.imd.model.usuario.*;
import com.imd.repository.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;

/** Coordena os fluxos físicos e digitais na mesma transação que o acervo e a fila. */
public final class EmprestimoMultaService {
    private final Banco banco;
    private final AcervoService acervo;
    private final EmprestimoRepository repository;
    private final UsuarioRepository usuarios;
    private final ReservaMaterialRepositoryJdbc reservasRepository;
    public EmprestimoMultaService(AcervoService acervo) {
        this.acervo=acervo; banco=acervo.getBanco(); repository=new EmprestimoRepository(banco);
        usuarios=new UsuarioRepository(banco.getFabrica()); reservasRepository=new ReservaMaterialRepositoryJdbc(banco);
    }
    private void proprioOuBibliotecario(Usuario operador,long leitor) {
        if(operador==null || operador.getId()==null) throw new AcessoNegadoException("Usuário não autenticado.");
        if(operador.getId()!=leitor && !operador.temPermissao(Permissao.CONSULTAR_QUALQUER_EMPRESTIMO)) throw new AcessoNegadoException("Operação permitida apenas para o próprio leitor.");
    }
    private Leitor leitor(long id) throws SQLException {
        var u=usuarios.buscarPorId(id).orElseThrow(()->new OperacaoInvalidaException("Leitor não encontrado."));
        if(!(u instanceof Leitor l)) throw new OperacaoInvalidaException("Usuário não é leitor.");
        return l;
    }
    private boolean possuiMultas(long id) throws SQLException {
        return banco.contar("SELECT COUNT(*) FROM multas m JOIN emprestimos e ON e.id=m.emprestimo_id WHERE e.leitor_id=? AND m.status='PENDENTE'",id)>0;
    }
    public long emprestar(Usuario operador,long leitorId,long materialId) throws SQLException {
        proprioOuBibliotecario(operador,leitorId);
        operador.exigirPermissao(Permissao.REALIZAR_EMPRESTIMO);
        return banco.transacao(() -> {
            processarPendencias();
            var leitor=leitor(leitorId);
            if(possuiMultas(leitorId)) throw new OperacaoInvalidaException("Leitor possui multa pendente.");
            if(banco.contar("SELECT COUNT(*) FROM emprestimos WHERE leitor_id=? AND status='ATIVO'",leitorId)>=leitor.limiteEmprestimos()) throw new OperacaoInvalidaException("Limite de empréstimos atingido.");
            var material=acervo.buscar(materialId);
            acervo.getReservas().materialLiberado(materialId);
            var propria=reservaDisponivel(leitorId,materialId);
            int livres=acervo.unidadesLivres(materialId)-acervo.getReservas().unidadesReservadas(materialId);
            if(propria.isEmpty() && livres<=0) throw new OperacaoInvalidaException("Material indisponível ou destinado à fila de reservas.");
            Emprestimo e=material.criarEmprestimo(leitor);
            long id=repository.salvar(e);
            if(e instanceof EmprestimoFisico f) banco.atualizar("UPDATE exemplares SET emprestado=TRUE WHERE codigo=?",f.getExemplar().getCodigo());
            else banco.atualizar("UPDATE materiais SET licencas_em_uso=? WHERE id=?",((EBook)material).getLicencasEmUso(),materialId);
            if(propria.isPresent()) acervo.getReservas().concluir(propria.get().getId());
            return id;
        });
    }
    private Optional<ReservaMaterial> reservaDisponivel(long leitor,long material) {
        return reservasRepository.buscarPorMaterial(material).stream().filter(r->r.getLeitorId()==leitor && r.getStatus()==StatusReservaMaterial.DISPONIVEL).findFirst();
    }
    public void devolver(Usuario operador,long id) throws SQLException {
        banco.transacao(() -> {
            processarPendencias();
            var e=repository.buscar(id);
            if(e instanceof EmprestimoFisico) operador.exigirPermissao(Permissao.REGISTRAR_DEVOLUCAO);
            else proprioOuBibliotecario(operador,e.getLeitor().getId());
            e.devolver(); repository.atualizar(e);
            for(var multa:e.getMultas()) if(multa.getId()==null) banco.inserir("INSERT INTO multas(emprestimo_id,valor,dias_atraso,status) VALUES (?,?,?,'PENDENTE')",id,multa.getValor(),multa.getDiasAtraso());
            acervo.getReservas().materialLiberado(e.getMaterial().getId()); return null;
        });
    }
    public void encerrarDigital(Usuario operador,long id) throws SQLException {
        banco.transacao(() -> {
            if(!(repository.buscar(id) instanceof EmprestimoEbook)) throw new OperacaoInvalidaException("Use a devolução física para este empréstimo.");
            devolver(operador,id); return null;
        });
    }
    public void revogar(Usuario operador,long id) throws SQLException {
        operador.exigirPermissao(Permissao.REVOGAR_EBOOK);
        banco.transacao(() -> {
            var e=repository.buscar(id);
            if(!(e instanceof EmprestimoEbook digital)) throw new OperacaoInvalidaException("Empréstimo não é digital.");
            digital.revogar(); repository.atualizar(e); acervo.getReservas().materialLiberado(e.getMaterial().getId()); return null;
        });
    }
    public void renovar(Usuario operador,long id) throws SQLException {
        operador.exigirPermissao(Permissao.RENOVAR_EMPRESTIMO);
        banco.transacao(() -> {
            processarPendencias(); var e=repository.buscar(id);
            proprioOuBibliotecario(operador,e.getLeitor().getId());
            if(possuiMultas(e.getLeitor().getId())) throw new OperacaoInvalidaException("Leitor possui multa pendente.");
            boolean outro=reservasRepository.buscarPorMaterial(e.getMaterial().getId()).stream().anyMatch(r->r.getStatus().estaAtiva() && r.getLeitorId()!=e.getLeitor().getId());
            if(outro) throw new OperacaoInvalidaException("Há outro leitor na fila de espera.");
            e.renovar(); repository.atualizar(e); return null;
        });
    }
    public void quitarMulta(Usuario operador,long id) throws SQLException {
        operador.exigirPermissao(Permissao.QUITAR_MULTA);
        banco.transacao(() -> {
            if(banco.atualizar("UPDATE multas SET status='PAGA' WHERE id=? AND status='PENDENTE'",id)==0) throw new OperacaoInvalidaException("Multa inexistente ou já paga.");
            return null;
        });
    }
    public List<Emprestimo> consultar(Usuario operador,long leitor) throws SQLException {
        proprioOuBibliotecario(operador,leitor);
        return banco.transacao(() -> { processarPendencias(); return repository.listar(leitor); });
    }
    public ReservaMaterial reservar(Usuario operador,long material) throws SQLException {
        operador.exigirPermissao(Permissao.RESERVAR_MATERIAL);
        return banco.transacao(() -> {
            processarPendencias(); acervo.buscar(material); leitor(operador.getId());
            if(banco.contar("SELECT COUNT(*) FROM emprestimos WHERE leitor_id=? AND material_id=? AND status='ATIVO'",operador.getId(),material)>0) throw new OperacaoInvalidaException("Você já possui empréstimo ativo deste material.");
            acervo.getReservas().materialLiberado(material);
            return acervo.getReservas().solicitar(operador.getId(),material);
        });
    }
    public void cancelarReserva(Usuario operador,long id) throws SQLException {
        operador.exigirPermissao(Permissao.CANCELAR_RESERVA_MATERIAL);
        banco.transacao(() -> { processarPendencias(); acervo.getReservas().cancelar(id,operador.getId()); return null; });
    }
    public List<ReservaMaterial> consultarReservas(Usuario operador) throws SQLException {
        return banco.transacao(() -> { processarPendencias(); return acervo.getReservas().consultarPorLeitor(operador.getId()); });
    }
    public List<ReservaMaterial> consultarFila(Usuario operador,long material) throws SQLException {
        operador.exigirPermissao(Permissao.CONSULTAR_ACERVO);
        return banco.transacao(() -> { processarPendencias(); acervo.buscar(material); return reservasRepository.buscarPorMaterial(material).stream().filter(r->r.getStatus().estaAtiva()).toList(); });
    }
    public void processarPendencias() throws SQLException {
        banco.transacao(() -> {
            for(var e:repository.listar(null)) if(e instanceof EmprestimoEbook && e.getStatus()==StatusEmprestimo.ATIVO && LocalDate.now().isAfter(e.getDataPrevista())) {
                // Recarrega após cada liberação para não sobrescrever o contador de outras licenças.
                var atual=repository.buscar(e.getId()); atual.expirar(); repository.atualizar(atual);
                acervo.getReservas().materialLiberado(e.getMaterial().getId());
            }
            acervo.getReservas().processarExpiracoes();
            for(long material:reservasRepository.buscarPorStatus(StatusReservaMaterial.AGUARDANDO).stream().map(ReservaMaterial::getMaterialId).distinct().toList()) acervo.getReservas().materialLiberado(material);
            return null;
        });
    }
}
