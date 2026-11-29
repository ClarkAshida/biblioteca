package com.imd.repository;

import com.imd.model.reserva.ReservaMaterial;
import com.imd.enums.StatusReservaMaterial;

import java.util.List;
import java.util.Optional;

public interface ReservaMaterialRepository {

    long proximoId();

    void salvar(ReservaMaterial reserva);

    Optional<ReservaMaterial> buscarPorId(long id);

    /** Reservas do material em ordem de solicitação (a fila de espera). */
    List<ReservaMaterial> buscarPorMaterial(long materialId);

    List<ReservaMaterial> buscarPorLeitor(long leitorId);

    List<ReservaMaterial> buscarPorStatus(StatusReservaMaterial status);

    /** Há reserva AGUARDANDO ou DISPONIVEL deste leitor para este material? */
    boolean existeReservaAtiva(long leitorId, long materialId);
}
