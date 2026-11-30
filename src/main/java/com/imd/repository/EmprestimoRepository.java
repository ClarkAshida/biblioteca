package com.imd.repository;

import com.imd.infraestrutura.banco.Banco;
import com.imd.enums.*;
import com.imd.model.acervo.*;
import com.imd.model.emprestimo.*;
import com.imd.model.usuario.Leitor;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public final class EmprestimoRepository {
    private final Banco banco;
    private final AcervoRepository acervo;
    private final UsuarioRepository usuarios;
    public EmprestimoRepository(Banco banco) {
        this.banco=banco; acervo=new AcervoRepository(banco); usuarios=new UsuarioRepository(banco.getFabrica());
    }
    public long salvar(Emprestimo e) throws SQLException {
        return banco.inserir("INSERT INTO emprestimos(tipo,leitor_id,material_id,exemplar_codigo,data_inicio,data_prevista,status) VALUES (?,?,?,?,?,?,?)",
                e instanceof EmprestimoFisico?"FISICO":"EBOOK",e.getLeitor().getId(),e.getMaterial().getId(),
                e instanceof EmprestimoFisico f?f.getExemplar().getCodigo():null,e.getDataInicio(),e.getDataPrevista(),e.getStatus().name());
    }
    public Emprestimo buscar(long id) throws SQLException {
        return banco.ler("SELECT * FROM emprestimos WHERE id=?",this::mapear,id).stream().findFirst()
                .orElseThrow(() -> new com.imd.exception.OperacaoInvalidaException("Empréstimo não encontrado."));
    }
    public List<Emprestimo> listar(Long leitor) throws SQLException {
        return leitor==null?banco.ler("SELECT * FROM emprestimos ORDER BY id",this::mapear)
                :banco.ler("SELECT * FROM emprestimos WHERE leitor_id=? ORDER BY id",this::mapear,leitor);
    }
    private Emprestimo mapear(ResultSet r) throws SQLException {
        long id=r.getLong("id");
        var leitor=(Leitor) usuarios.buscarPorId(r.getLong("leitor_id")).orElseThrow();
        var material=acervo.buscar(r.getLong("material_id"));
        Emprestimo e;
        LocalDate inicio=r.getDate("data_inicio").toLocalDate();
        if(material instanceof LivroFisico livro) {
            String codigo=r.getString("exemplar_codigo");
            var exemplar=livro.getExemplares().stream().filter(x->x.getCodigo().equals(codigo)).findFirst().orElseThrow();
            e=new EmprestimoFisico(id,leitor,exemplar,inicio);
        } else e=new EmprestimoEbook(id,leitor,(EBook) material,inicio);
        var encerramento=r.getDate("data_encerramento");
        e.restaurar(r.getDate("data_prevista").toLocalDate(),encerramento==null?null:encerramento.toLocalDate(),StatusEmprestimo.valueOf(r.getString("status")));
        for(var multa:multasDoEmprestimo(id)) e.adicionarMulta(multa);
        return e;
    }
    public List<Multa> multasDoEmprestimo(long id) throws SQLException {
        return banco.ler("SELECT * FROM multas WHERE emprestimo_id=? ORDER BY id",r->{
            var multa=new Multa(r.getLong("id"),r.getDouble("valor"),r.getInt("dias_atraso"));
            multa.restaurarStatus(StatusMulta.valueOf(r.getString("status"))); return multa;
        },id);
    }
    public void atualizar(Emprestimo e) throws SQLException {
        banco.atualizar("UPDATE emprestimos SET data_prevista=?,data_encerramento=?,status=? WHERE id=?",e.getDataPrevista(),e.getDataEncerramento(),e.getStatus().name(),e.getId());
        if(e instanceof EmprestimoFisico f) banco.atualizar("UPDATE exemplares SET emprestado=? WHERE codigo=?",f.getExemplar().isEmprestado(),f.getExemplar().getCodigo());
        else banco.atualizar("UPDATE materiais SET licencas_em_uso=? WHERE id=?",((EBook)e.getMaterial()).getLicencasEmUso(),e.getMaterial().getId());
    }
}
