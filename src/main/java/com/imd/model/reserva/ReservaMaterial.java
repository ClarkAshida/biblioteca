package com.imd.model.reserva;

import com.imd.exception.ReservaInvalidaException;
import com.imd.enums.StatusReservaMaterial;

import java.time.Duration;
import java.time.Instant;

/** Reserva de um livro físico ou e-book por um leitor, ocupando uma posição na fila de espera. */
public class ReservaMaterial {

    private final long id;
    private final long leitorId;
    private final long materialId;
    private final Instant dataSolicitacao;
    private Instant prazoRetirada; // definido apenas quando fica DISPONIVEL
    private StatusReservaMaterial status = StatusReservaMaterial.AGUARDANDO;

    public ReservaMaterial(long id, long leitorId, long materialId, Instant dataSolicitacao) {
        this.id = id;
        this.leitorId = leitorId;
        this.materialId = materialId;
        this.dataSolicitacao = dataSolicitacao;
    }

    /** Material liberado para este leitor: ele tem {@code prazo} para realizar o empréstimo. */
    public void disponibilizar(Instant agora, Duration prazo) {
        transitarPara(StatusReservaMaterial.DISPONIVEL);
        this.prazoRetirada = agora.plus(prazo);
    }

    /** O leitor realizou o empréstimo dentro do prazo. */
    public void concluir(Instant agora) {
        if (prazoVencido(agora)) {
            throw new ReservaInvalidaException("O prazo de retirada da reserva " + id + " já venceu.");
        }
        transitarPara(StatusReservaMaterial.CONCLUIDA);
    }

    /** O leitor saiu da fila (ou desistiu da retirada). */
    public void cancelar() {
        transitarPara(StatusReservaMaterial.CANCELADA);
    }

    /** O prazo de retirada acabou sem empréstimo. */
    public void expirar() {
        transitarPara(StatusReservaMaterial.EXPIRADA);
    }

    public boolean prazoVencido(Instant agora) {
        return status == StatusReservaMaterial.DISPONIVEL
            && prazoRetirada != null
            && !agora.isBefore(prazoRetirada);
    }

    private void transitarPara(StatusReservaMaterial destino) {
        if (!status.podeIrPara(destino)) {
            throw new ReservaInvalidaException(
                "Reserva " + id + ": transição inválida de " + status + " para " + destino + ".");
        }
        this.status = destino;
    }

    public long getId() { return id; }
    public long getLeitorId() { return leitorId; }
    public long getMaterialId() { return materialId; }
    public Instant getDataSolicitacao() { return dataSolicitacao; }
    public Instant getPrazoRetirada() { return prazoRetirada; }
    public StatusReservaMaterial getStatus() { return status; }

    public static ReservaMaterial restaurar(long id, long leitorId, long materialId,
            Instant solicitacao, Instant prazo, StatusReservaMaterial status) {
        var reserva = new ReservaMaterial(id, leitorId, materialId, solicitacao);
        reserva.prazoRetirada = prazo;
        reserva.status = status;
        return reserva;
    }

    @Override
    public String toString() {
        return "ReservaMaterial{id=" + id + ", leitor=" + leitorId + ", material=" + materialId
            + ", status=" + status + ", prazoRetirada=" + prazoRetirada + "}";
    }
}
