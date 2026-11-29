package com.imd.repository;

import com.imd.model.reserva.ReservaMaterial;
import com.imd.enums.StatusReservaMaterial;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Implementação em memória (o projeto ainda não tem banco de dados). */
public class ReservaMaterialRepositoryMemoria implements ReservaMaterialRepository {

    private static final Comparator<ReservaMaterial> ORDEM_FILA =
            Comparator.comparing(ReservaMaterial::getDataSolicitacao)
                    .thenComparingLong(ReservaMaterial::getId);

    private final Map<Long, ReservaMaterial> reservas = new ConcurrentHashMap<>();
    private final AtomicLong sequencia = new AtomicLong();

    @Override
    public long proximoId() {
        return sequencia.incrementAndGet();
    }

    @Override
    public void salvar(ReservaMaterial reserva) {
        reservas.put(reserva.getId(), reserva);
    }

    @Override
    public Optional<ReservaMaterial> buscarPorId(long id) {
        return Optional.ofNullable(reservas.get(id));
    }

    @Override
    public List<ReservaMaterial> buscarPorMaterial(long materialId) {
        return reservas.values().stream()
                .filter(r -> r.getMaterialId() == materialId)
                .sorted(ORDEM_FILA)
                .toList();
    }

    @Override
    public List<ReservaMaterial> buscarPorLeitor(long leitorId) {
        return reservas.values().stream()
                .filter(r -> r.getLeitorId() == leitorId)
                .sorted(ORDEM_FILA)
                .toList();
    }

    @Override
    public List<ReservaMaterial> buscarPorStatus(StatusReservaMaterial status) {
        return reservas.values().stream()
                .filter(r -> r.getStatus() == status)
                .sorted(ORDEM_FILA)
                .toList();
    }

    @Override
    public boolean existeReservaAtiva(long leitorId, long materialId) {
        return reservas.values().stream().anyMatch(r ->
                r.getLeitorId() == leitorId
                        && r.getMaterialId() == materialId
                        && r.getStatus().estaAtiva());
    }
}
