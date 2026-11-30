package com.imd.model.emprestimo;

import com.imd.enums.StatusEmprestimo;
import com.imd.model.acervo.Material;
import com.imd.model.usuario.Leitor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public abstract class Emprestimo {

    private Long id;
    private LocalDate dataInicio;
    private LocalDate dataPrevista;
    private LocalDate dataEncerramento;
    private StatusEmprestimo status;
    private Leitor leitor;
    private final List<Multa> multas = new ArrayList<>();

    protected Emprestimo(Long id, Leitor leitor, LocalDate dataInicio) {
        this.id = id;
        this.leitor = leitor;
        this.dataInicio = dataInicio;
        this.status = StatusEmprestimo.ATIVO;
        this.dataPrevista = dataInicio.plusDays(leitor.prazoEmprestimo());
    }

    public boolean renovar() {
        exigirAtivo();
        if(getMaterial().getReservas().stream().anyMatch(r->r.getStatus().estaAtiva() && r.getLeitorId()!=leitor.getId()))
            throw new com.imd.exception.OperacaoInvalidaException("Há outro leitor na fila de espera.");
        if (leitor.possuiMultasPendentes()) throw new com.imd.exception.OperacaoInvalidaException("Leitor possui multa pendente.");
        dataPrevista = dataPrevista.plusDays(leitor.prazoEmprestimo());
        return true;
    }

    protected void exigirAtivo() {
        if (status != StatusEmprestimo.ATIVO) throw new com.imd.exception.OperacaoInvalidaException("Empréstimo já encerrado.");
    }

    protected void encerrar(StatusEmprestimo destino) {
        exigirAtivo();
        status = destino;
        dataEncerramento = LocalDate.now();
    }

    public void restaurar(LocalDate prevista, LocalDate encerramento, StatusEmprestimo status) {
        this.dataPrevista = prevista; this.dataEncerramento = encerramento; this.status = status;
    }

    public void adicionarMulta(Multa multa) { multas.add(multa); }

    /** R$ 1 no primeiro dia, R$ 2 no segundo etc.; três dias acumulam R$ 6. */
    public static double multaProgressiva(long dias) {
        return dias <= 0 ? 0 : java.math.BigDecimal.valueOf(dias)
                .multiply(java.math.BigDecimal.valueOf(dias + 1)).divide(java.math.BigDecimal.valueOf(2)).doubleValue();
    }

    public abstract void devolver();

    public abstract void expirar();

    public abstract double calcularMulta();

    public abstract Material getMaterial();

    public Long getId() {
        return id;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public LocalDate getDataPrevista() {
        return dataPrevista;
    }

    public LocalDate getDataEncerramento() {
        return dataEncerramento;
    }

    public StatusEmprestimo getStatus() {
        return status;
    }

    public Leitor getLeitor() {
        return leitor;
    }

    public List<Multa> getMultas() {
        return List.copyOf(multas);
    }
}
