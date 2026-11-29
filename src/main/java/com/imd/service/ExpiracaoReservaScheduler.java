package com.imd.service;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Temporizador que expira reservas vencidas e libera o próximo da fila automaticamente. */
public class ExpiracaoReservaScheduler implements AutoCloseable {

    private final ReservaMaterialService servico;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
        Thread thread = new Thread(tarefa, "expiracao-reservas");
        thread.setDaemon(true); // não impede o programa de encerrar
        return thread;
    });

    public ExpiracaoReservaScheduler(ReservaMaterialService servico) {
        this.servico = servico;
    }

    public void iniciar(Duration intervalo) {
        executor.scheduleWithFixedDelay(this::executarComSeguranca, 0, intervalo.toMillis(), TimeUnit.MILLISECONDS);
    }

    // Uma exceção não tratada cancelaria as próximas execuções em silêncio.
    private void executarComSeguranca() {
        try {
            servico.processarExpiracoes();
        } catch (RuntimeException e) {
            System.err.println("Falha ao processar expiração de reservas: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}