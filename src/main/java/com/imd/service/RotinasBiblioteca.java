package com.imd.service;

import java.io.PrintStream;
import java.util.concurrent.*;

/** Processa vencimentos ao iniciar e periodicamente, mesmo enquanto o console aguarda entrada. */
public final class RotinasBiblioteca implements AutoCloseable {
    private final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"manutencao-biblioteca");t.setDaemon(true);return t;});
    private final EmprestimoMultaService emprestimos;
    private final SalaService salas;
    private final PrintStream saida;
    public RotinasBiblioteca(EmprestimoMultaService emprestimos,SalaService salas,PrintStream saida) {
        this.emprestimos=emprestimos;this.salas=salas;this.saida=saida;
    }
    public void iniciar() {
        processar(); executor.scheduleWithFixedDelay(this::processar,30,30,TimeUnit.SECONDS);
    }
    private void processar() {
        try { emprestimos.processarPendencias(); salas.expirarReservasNaoUtilizadas(); }
        catch(Exception e) { saida.println("Não foi possível processar vencimentos: "+e.getMessage()); }
    }
    public void close() { executor.shutdownNow(); }
}
