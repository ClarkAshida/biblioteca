package com.imd.model.emprestimo;

import com.imd.enums.StatusMulta;

public class Multa {

    private Long id;
    private double valor;
    private int diasAtraso;
    private StatusMulta status;

    public Multa(Long id, double valor, int diasAtraso) {
        this.id = id;
        this.valor = valor;
        this.diasAtraso = diasAtraso;
        this.status = StatusMulta.PENDENTE;
    }

    public void quitar() {
        if (status == StatusMulta.PAGA) throw new com.imd.exception.OperacaoInvalidaException("Multa já paga.");
        status = StatusMulta.PAGA;
    }

    public void restaurarStatus(StatusMulta status) { this.status = java.util.Objects.requireNonNull(status); }

    public Long getId() {
        return id;
    }

    public double getValor() {
        return valor;
    }

    public int getDiasAtraso() {
        return diasAtraso;
    }

    public StatusMulta getStatus() {
        return status;
    }
}
