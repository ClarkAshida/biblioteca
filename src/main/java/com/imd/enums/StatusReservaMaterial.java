package com.imd.model;

import java.util.EnumSet;
import java.util.Set;

/*
 * Estados de uma reserva de material e as transições permitidas.
 *
 * AGUARDANDO -> DISPONIVEL | CANCELADA
 * DISPONIVEL -> CONCLUIDA | CANCELADA | EXPIRADA
 * CONCLUIDA, CANCELADA e EXPIRADA são finais.
 */
public enum StatusReservaMaterial {
    AGUARDANDO,
    DISPONIVEL,
    CONCLUIDA,
    CANCELADA,
    EXPIRADA;

    public Set<StatusReservaMaterial> proximosPermitidos() {
        return switch (this) {
            case AGUARDANDO -> EnumSet.of(DISPONIVEL, CANCELADA);
            case DISPONIVEL -> EnumSet.of(CONCLUIDA, CANCELADA, EXPIRADA);
            case CONCLUIDA, CANCELADA, EXPIRADA -> EnumSet.noneOf(StatusReservaMaterial.class);
        };
    }

    public boolean podeIrPara(StatusReservaMaterial destino) {
        return proximosPermitidos().contains(destino);
    }

    /** Reserva ainda ocupa um lugar na fila (aguardando ou com a retirada liberada). */
    public boolean estaAtiva() {
        return this == AGUARDANDO || this == DISPONIVEL;
    }
}
