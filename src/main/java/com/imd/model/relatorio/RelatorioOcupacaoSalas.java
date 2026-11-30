package com.imd.model.relatorio;

import java.time.LocalDate;

public class RelatorioOcupacaoSalas extends Relatorio {
    private final com.imd.infraestrutura.banco.Banco banco;

    public RelatorioOcupacaoSalas() {
        this(new com.imd.infraestrutura.banco.Banco(com.imd.infraestrutura.banco.FabricaConexoes.padrao()));
    }
    public RelatorioOcupacaoSalas(com.imd.infraestrutura.banco.Banco banco) { this.banco=banco; }

    @Override
    public String gerar(LocalDate inicio, LocalDate fim) {
        if(inicio==null || fim==null || inicio.isAfter(fim)) throw new IllegalArgumentException("Período inválido.");
        try {
            return banco.transacao(() -> {
                var linhas=banco.ler("SELECT s.identificacao,r.data,r.horario_inicio,r.horario_fim,r.status,r.hora_check_in,r.hora_check_out FROM reservas_sala r JOIN salas_estudo s ON s.id=r.sala_id WHERE r.data BETWEEN ? AND ? ORDER BY r.data,r.horario_inicio,r.id",r -> {
                    var entrada=r.getTime("hora_check_in"); var saida=r.getTime("hora_check_out");
                    long minutos=entrada==null || saida==null?0:java.time.Duration.between(entrada.toLocalTime(),saida.toLocalTime()).toMinutes();
                    return String.format("%s | %s %s-%s | %s | Ocupação registrada: %d min%n",r.getString("identificacao"),r.getDate("data"),r.getTime("horario_inicio"),r.getTime("horario_fim"),r.getString("status"),minutos);
                },inicio,fim);
                return "Relatório de Ocupação das Salas ("+inicio+" a "+fim+")\n"+(linhas.isEmpty()?"Nenhuma reserva no período.\n":String.join("",linhas));
            });
        } catch(java.sql.SQLException e) { throw new IllegalStateException("Falha no relatório de salas.",e); }
    }
}
