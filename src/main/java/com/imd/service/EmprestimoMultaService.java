package com.imd.service;

import com.imd.enums.Permissao;
import com.imd.enums.StatusEmprestimo;
import com.imd.enums.StatusMulta;
import com.imd.exception.AcessoNegadoException;
import com.imd.exception.DadosInvalidosException;
import com.imd.model.acervo.Exemplar;
import com.imd.model.emprestimo.EmprestimoFisico;
import com.imd.model.usuario.Leitor;
import com.imd.model.usuario.Usuario;
import com.imd.repository.jdbc.EmprestimoFisicoRepository;
import com.imd.repository.jdbc.EmprestimoFisicoRepository.RegistroEmprestimoFisico;
import com.imd.repository.jdbc.MultaRepository;
import com.imd.repository.jdbc.MultaRepository.RegistroMulta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

public class EmprestimoMultaService {

    private static final BigDecimal VALOR_MULTA_POR_DIA = BigDecimal.valueOf(2.50);

    private final EmprestimoFisicoRepository emprestimoRepository;
    private final MultaRepository multaRepository;
    private final AcervoFisicoService acervoFisicoService;
    private final ReservaMaterialService reservaService;

    public EmprestimoMultaService(EmprestimoFisicoRepository emprestimoRepository,
                                  MultaRepository multaRepository,
                                  AcervoFisicoService acervoFisicoService,
                                  ReservaMaterialService reservaService) {
        this.emprestimoRepository = emprestimoRepository;
        this.multaRepository = multaRepository;
        this.acervoFisicoService = acervoFisicoService;
        this.reservaService = reservaService;
    }

    public long realizarEmprestimoFisico(Usuario operador, Leitor leitor, long materialId, LocalDate dataInicio)
            throws SQLException {
        validarOperadorComPermissao(operador, Permissao.REALIZAR_EMPRESTIMO);
        if (leitor == null || leitor.getId() == null) {
            throw new DadosInvalidosException("Leitor inválido para empréstimo.");
        }
        if (dataInicio == null) {
            throw new DadosInvalidosException("Data de início obrigatória.");
        }
        if (multaRepository.possuiMultaPendente(leitor.getId())) {
            throw new DadosInvalidosException("Leitor possui multa pendente.");
        }
        int ativos = emprestimoRepository.contarEmprestimosAtivosPorLeitor(leitor.getId());
        if (ativos >= leitor.limiteEmprestimos()) {
            throw new DadosInvalidosException("Leitor atingiu o limite de empréstimos ativos.");
        }

        int livres = acervoFisicoService.contarExemplaresLivres(materialId);
        int reservadas = reservaService != null ? reservaService.unidadesReservadas(materialId) : 0;
        if (livres - reservadas <= 0) {
            throw new DadosInvalidosException("Não há exemplares disponíveis para empréstimo.");
        }

        Exemplar exemplar = acervoFisicoService.buscarExemplarDisponivel(materialId)
                .orElseThrow(() -> new DadosInvalidosException("Exemplar disponível não encontrado."));

        LocalDate dataPrevista = dataInicio.plusDays(leitor.prazoEmprestimo());
        EmprestimoFisico emprestimo = new EmprestimoFisico(null, leitor, exemplar, dataInicio);
        long id = emprestimoRepository.salvar(emprestimo, dataPrevista);
        emprestimoRepository.marcarExemplarEmprestado(exemplar.getCodigo(), true);
        return id;
    }

    public Optional<RegistroMulta> registrarDevolucao(Usuario operador, long emprestimoId, LocalDate dataDevolucao)
            throws SQLException {
        validarOperadorComPermissao(operador, Permissao.REGISTRAR_DEVOLUCAO);
        if (dataDevolucao == null) {
            throw new DadosInvalidosException("Data de devolução obrigatória.");
        }
        RegistroEmprestimoFisico reg = emprestimoRepository.buscarPorId(emprestimoId)
                .orElseThrow(() -> new DadosInvalidosException("Empréstimo não encontrado: " + emprestimoId));
        if (reg.status() != StatusEmprestimo.ATIVO) {
            throw new DadosInvalidosException("Empréstimo não está ativo.");
        }

        emprestimoRepository.atualizarEstado(emprestimoId, reg.dataPrevista(), dataDevolucao, StatusEmprestimo.DEVOLVIDO);
        emprestimoRepository.marcarExemplarEmprestado(reg.exemplar().getCodigo(), false);

        if (reservaService != null) {
            reservaService.materialLiberado(reg.exemplar().getLivro().getId());
        }

        long diasAtraso = ChronoUnit.DAYS.between(reg.dataPrevista(), dataDevolucao);
        if (diasAtraso > 0) {
            double valor = calcularValorMulta((int) diasAtraso);
            long multaId = multaRepository.salvar(emprestimoId, valor, (int) diasAtraso, StatusMulta.PENDENTE);
            return multaRepository.buscarPorId(multaId);
        }
        return Optional.empty();
    }

    public LocalDate renovarEmprestimo(Usuario operador, long emprestimoId, long leitorId, int diasExtensao)
            throws SQLException {
        validarOperadorComPermissao(operador, Permissao.RENOVAR_EMPRESTIMO);
        if (diasExtensao <= 0) {
            throw new DadosInvalidosException("Dias de extensão devem ser maiores que zero.");
        }
        RegistroEmprestimoFisico reg = emprestimoRepository.buscarPorId(emprestimoId)
                .orElseThrow(() -> new DadosInvalidosException("Empréstimo não encontrado: " + emprestimoId));
        if (reg.leitorId() != leitorId) {
            throw new DadosInvalidosException("O empréstimo não pertence ao leitor informado.");
        }
        if (reg.status() != StatusEmprestimo.ATIVO) {
            throw new DadosInvalidosException("Apenas empréstimos ativos podem ser renovados.");
        }
        if (multaRepository.possuiMultaPendente(leitorId)) {
            throw new DadosInvalidosException("Não é possível renovar com multa pendente.");
        }
        long materialId = reg.exemplar().getLivro().getId();
        if (reservaService != null && reservaService.existeLeitorAguardando(materialId, leitorId)) {
            throw new DadosInvalidosException("Há outro leitor aguardando na fila deste material.");
        }

        LocalDate novaDataPrevista = reg.dataPrevista().plusDays(diasExtensao);
        emprestimoRepository.atualizarEstado(emprestimoId, novaDataPrevista, reg.dataEncerramento(), reg.status());
        return novaDataPrevista;
    }

    public void quitarMulta(Usuario operador, long multaId) throws SQLException {
        validarOperadorComPermissao(operador, Permissao.QUITAR_MULTA);
        RegistroMulta multa = multaRepository.buscarPorId(multaId)
                .orElseThrow(() -> new DadosInvalidosException("Multa não encontrada: " + multaId));
        if (multa.status() == StatusMulta.PAGA) {
            throw new DadosInvalidosException("Multa já está paga.");
        }
        multaRepository.atualizarStatus(multaId, StatusMulta.PAGA);
    }

    public List<RegistroEmprestimoFisico> consultarEmprestimosLeitor(Usuario operador, long leitorId) throws SQLException {
        validarPermissaoConsultaLeitor(operador, leitorId);
        return emprestimoRepository.listarPorLeitor(leitorId);
    }

    public List<RegistroMulta> consultarMultasLeitor(Usuario operador, long leitorId) throws SQLException {
        validarPermissaoConsultaLeitor(operador, leitorId);
        return multaRepository.listarPorLeitor(leitorId);
    }

    public double calcularValorMulta(int diasAtraso) {
        if (diasAtraso <= 0) {
            return 0.0;
        }
        return VALOR_MULTA_POR_DIA
                .multiply(BigDecimal.valueOf(diasAtraso))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private void validarOperadorComPermissao(Usuario operador, Permissao permissao) {
        if (operador == null) {
            throw new AcessoNegadoException("Usuário não autenticado.");
        }
        operador.exigirPermissao(permissao);
    }

    private void validarPermissaoConsultaLeitor(Usuario operador, long leitorId) {
        if (operador == null) {
            throw new AcessoNegadoException("Usuário não autenticado.");
        }
        if (operador.temPermissao(Permissao.CONSULTAR_QUALQUER_EMPRESTIMO)) {
            return;
        }
        operador.exigirPermissao(Permissao.CONSULTAR_PROPRIOS_EMPRESTIMOS);
        if (operador.getId() == null || operador.getId() != leitorId) {
            throw new AcessoNegadoException("Você não tem permissão para consultar dados de outro leitor.");
        }
    }
}