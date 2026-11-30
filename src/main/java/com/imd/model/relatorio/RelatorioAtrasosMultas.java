package com.imd.model.relatorio;

import com.imd.infraestrutura.banco.FabricaConexoes;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public class RelatorioAtrasosMultas extends Relatorio {

    private static final Locale LOCALE_PT_BR = Locale.of("pt", "BR");

    private final FabricaConexoes fabrica;

    public RelatorioAtrasosMultas() {
        super();
        this.fabrica = FabricaConexoes.padrao();
    }

    public RelatorioAtrasosMultas(FabricaConexoes fabrica) {
        super();
        this.fabrica = fabrica;
    }

    @Override
    public String gerar(LocalDate inicio, LocalDate fim) {
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            throw new IllegalArgumentException("Período inválido para relatório de atrasos e multas.");
        }
        if (fabrica == null) {
            throw new IllegalStateException("FabricaConexoes não informada para RelatorioAtrasosMultas.");
        }

        LocalDate hoje = LocalDate.now();
        Date dataHojeSql = Date.valueOf(hoje);

        String sql = """
                SELECT e.id AS emprestimo_id,
                       u.nome AS leitor_nome,
                       e.exemplar_codigo,
                       e.status AS status_emprestimo,
                       e.data_prevista,
                       e.data_encerramento,
                       m.dias_atraso AS dias_atraso_multa,
                       COALESCE(m.valor, 0.0) AS valor_multa,
                       COALESCE(m.status, 'SEM_MULTA') AS status_multa
                FROM emprestimos e
                JOIN usuarios u ON u.id = e.leitor_id
                LEFT JOIN multas m ON m.emprestimo_id = e.id
                WHERE e.tipo = 'FISICO'
                  AND e.data_inicio BETWEEN ? AND ?
                  AND (
                        m.id IS NOT NULL
                        OR (e.data_encerramento IS NOT NULL AND e.data_encerramento > e.data_prevista)
                        OR (e.status = 'ATIVO' AND e.data_prevista < ?)
                      )
                ORDER BY e.id
                """;

        StringBuilder sb = new StringBuilder();
        sb.append("Relatório de Atrasos e Multas (")
          .append(inicio)
          .append(" a ")
          .append(fim)
          .append(")\n");

        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setDate(1, Date.valueOf(inicio));
            s.setDate(2, Date.valueOf(fim));
            s.setDate(3, dataHojeSql);
            try (ResultSet r = s.executeQuery()) {
                boolean encontrou = false;
                while (r.next()) {
                    encontrou = true;
                    int diasAtraso = resolverDiasAtraso(r, hoje);
                    sb.append(String.format(
                            LOCALE_PT_BR,
                            "Empréstimo #%d | Leitor: %s | Exemplar: %s | Atraso: %d dias | Multa: R$ %.2f (%s)%n",
                            r.getLong("emprestimo_id"),
                            r.getString("leitor_nome"),
                            r.getString("exemplar_codigo"),
                            diasAtraso,
                            r.getDouble("valor_multa"),
                            r.getString("status_multa")
                    ));
                }
                if (!encontrou) {
                    sb.append("Nenhum atraso ou multa encontrado no período.\n");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao gerar relatório de atrasos e multas.", e);
        }

        return sb.toString();
    }

    private int resolverDiasAtraso(ResultSet r, LocalDate hoje) throws SQLException {
        int diasMulta = r.getInt("dias_atraso_multa");
        if (!r.wasNull() && diasMulta > 0) {
            return diasMulta;
        }
        Date dataPrevistaSql = r.getDate("data_prevista");
        if (dataPrevistaSql == null) {
            return 0;
        }
        LocalDate dataPrevista = dataPrevistaSql.toLocalDate();
        Date dataEncerramentoSql = r.getDate("data_encerramento");
        LocalDate referencia = dataEncerramentoSql != null ? dataEncerramentoSql.toLocalDate() : hoje;
        long diff = ChronoUnit.DAYS.between(dataPrevista, referencia);
        return diff > 0 ? (int) diff : 0;
    }
}
