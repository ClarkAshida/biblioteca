package com.imd.model.relatorio;

import java.time.LocalDate;

public class RelatorioUtilizacaoEbooks extends Relatorio {
    private final com.imd.infraestrutura.banco.Banco banco;

    public RelatorioUtilizacaoEbooks() {
        this(new com.imd.infraestrutura.banco.Banco(com.imd.infraestrutura.banco.FabricaConexoes.padrao()));
    }
    public RelatorioUtilizacaoEbooks(com.imd.infraestrutura.banco.Banco banco) { this.banco=banco; }

    @Override
    public String gerar(LocalDate inicio, LocalDate fim) {
        if(inicio==null || fim==null || inicio.isAfter(fim)) throw new IllegalArgumentException("Período inválido.");
        try {
            return banco.transacao(() -> {
                var linhas=banco.ler("SELECT m.titulo,COUNT(*) AS total,SUM(CASE WHEN e.status='ATIVO' THEN 1 ELSE 0 END) AS ativos FROM emprestimos e JOIN materiais m ON m.id=e.material_id WHERE e.tipo='EBOOK' AND e.data_inicio BETWEEN ? AND ? GROUP BY m.id,m.titulo ORDER BY m.titulo",r->String.format("%s | Empréstimos no período: %d | Ainda ativos: %d%n",r.getString("titulo"),r.getLong("total"),r.getLong("ativos")),inicio,fim);
                return "Relatório de Utilização dos E-books ("+inicio+" a "+fim+")\n"+(linhas.isEmpty()?"Nenhum empréstimo digital no período.\n":String.join("",linhas));
            });
        } catch(java.sql.SQLException e) { throw new IllegalStateException("Falha no relatório de e-books.",e); }
    }
}
