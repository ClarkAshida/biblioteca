package com.imd.service;

import com.imd.exception.ReservaInvalidaException;
import com.imd.enums.StatusReservaMaterial;
import com.imd.repository.ReservaMaterialRepository;
import com.imd.model.reserva.ReservaMaterial;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Regras da fila de espera de livros físicos e e-books.
 * Os métodos são synchronized porque o temporizador de expiração roda em outra thread.
 */
public class ReservaMaterialService {

    public static final Duration PRAZO_RETIRADA_PADRAO = Duration.ofHours(24);

    private final ReservaMaterialRepository repositorio;
    private final DisponibilidadeMaterial disponibilidade;
    private final Duration prazoRetirada;
    private final Clock relogio;

    public ReservaMaterialService(ReservaMaterialRepository repositorio,
                                  DisponibilidadeMaterial disponibilidade) {
        this(repositorio, disponibilidade, PRAZO_RETIRADA_PADRAO, Clock.systemDefaultZone());
    }

    public ReservaMaterialService(ReservaMaterialRepository repositorio,
                                  DisponibilidadeMaterial disponibilidade,
                                  Duration prazoRetirada,
                                  Clock relogio) {
        this.repositorio = repositorio;
        this.disponibilidade = disponibilidade;
        this.prazoRetirada = prazoRetirada;
        this.relogio = relogio;
    }

    /**
     * Solicita reserva (entra na fila de espera como AGUARDANDO).
     * Só é aceita com o material indisponível; havendo unidade livre, o leitor deve emprestar.
     */
    public synchronized ReservaMaterial solicitar(long leitorId, long materialId) {
        if (repositorio.existeReservaAtiva(leitorId, materialId)) {
            throw new ReservaInvalidaException("O leitor já possui uma reserva ativa para este material.");
        }
        if (disponibilidade.unidadesLivres(materialId) - unidadesReservadas(materialId) > 0) {
            throw new ReservaInvalidaException("Material disponível: realize o empréstimo em vez de reservar.");
        }
        ReservaMaterial reserva =
                new ReservaMaterial(repositorio.proximoId(), leitorId, materialId, relogio.instant());
        repositorio.salvar(reserva);
        return reserva;
    }

    /** Regra de renovação: bloqueada se há outro leitor aguardando na fila do material. */
    public synchronized boolean existeLeitorAguardando(long materialId, long leitorId) {
        return repositorio.buscarPorMaterial(materialId).stream().anyMatch(r ->
                r.getStatus() == StatusReservaMaterial.AGUARDANDO && r.getLeitorId() != leitorId);
    }

    /** O leitor sai da fila. Só AGUARDANDO e DISPONIVEL podem ser canceladas. */
    public synchronized void cancelar(long reservaId, long leitorId) {
        ReservaMaterial reserva = buscar(reservaId);
        if (reserva.getLeitorId() != leitorId) {
            throw new ReservaInvalidaException("A reserva " + reservaId + " pertence a outro leitor.");
        }
        reserva.cancelar();
        repositorio.salvar(reserva);
        processarFila(reserva.getMaterialId()); // se estava DISPONIVEL, libera o próximo
    }

    /** Chamado pelo módulo de empréstimos quando o leitor retira o material dentro do prazo. */
    public synchronized void concluir(long reservaId) {
        ReservaMaterial reserva = buscar(reservaId);
        reserva.concluir(relogio.instant());
        repositorio.salvar(reserva);
    }

    /** Chamado quando um exemplar é devolvido ou uma licença é liberada. */
    public synchronized void materialLiberado(long materialId) {
        processarFila(materialId);
    }

    /**
     * Expira reservas DISPONIVEL com prazo vencido e libera o próximo da fila.
     * Executado periodicamente pelo {@code ExpiracaoReservaScheduler}.
     *
     * @return quantidade de reservas expiradas
     */
    public synchronized int processarExpiracoes() {
        Instant agora = relogio.instant();
        Set<Long> materiaisAfetados = new LinkedHashSet<>();
        int expiradas = 0;
        for (ReservaMaterial reserva : repositorio.buscarPorStatus(StatusReservaMaterial.DISPONIVEL)) {
            if (reserva.prazoVencido(agora)) {
                reserva.expirar();
                repositorio.salvar(reserva);
                materiaisAfetados.add(reserva.getMaterialId());
                expiradas++;
            }
        }
        materiaisAfetados.forEach(this::processarFila);
        return expiradas;
    }

    /** Posição (1 = primeiro) entre as reservas ativas do material. */
    public synchronized int posicaoNaFila(long reservaId) {
        ReservaMaterial reserva = buscar(reservaId);
        if (!reserva.getStatus().estaAtiva()) {
            throw new ReservaInvalidaException("A reserva " + reservaId + " não está na fila.");
        }
        int posicao = 1;
        for (ReservaMaterial r : repositorio.buscarPorMaterial(reserva.getMaterialId())) {
            if (r.getId() == reservaId) {
                return posicao;
            }
            if (r.getStatus().estaAtiva()) {
                posicao++;
            }
        }
        throw new IllegalStateException("Reserva ativa fora da fila do material.");
    }

    /**
     * Reservas DISPONIVEL seguram uma unidade para o leitor. O módulo de empréstimos deve
     * descontar este valor ao checar se um terceiro pode pegar o material.
     */
    public synchronized int unidadesReservadas(long materialId) {
        return (int) repositorio.buscarPorMaterial(materialId).stream()
                .filter(r -> r.getStatus() == StatusReservaMaterial.DISPONIVEL)
                .count();
    }

    public synchronized List<ReservaMaterial> consultarPorLeitor(long leitorId) {
        return repositorio.buscarPorLeitor(leitorId);
    }

    /** Promove, em ordem de solicitação, tantos AGUARDANDO quantas forem as unidades livres. */
    private void processarFila(long materialId) {
        List<ReservaMaterial> fila = repositorio.buscarPorMaterial(materialId);
        long seguradas = fila.stream()
                .filter(r -> r.getStatus() == StatusReservaMaterial.DISPONIVEL)
                .count();
        long livres = disponibilidade.unidadesLivres(materialId) - seguradas;
        Instant agora = relogio.instant();
        for (ReservaMaterial reserva : fila) {
            if (livres <= 0) {
                break;
            }
            if (reserva.getStatus() == StatusReservaMaterial.AGUARDANDO) {
                reserva.disponibilizar(agora, prazoRetirada);
                repositorio.salvar(reserva);
                livres--;
            }
        }
    }

    private ReservaMaterial buscar(long reservaId) {
        return repositorio.buscarPorId(reservaId)
                .orElseThrow(() -> new ReservaInvalidaException("Reserva " + reservaId + " não encontrada."));
    }
}
