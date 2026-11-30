package com.imd.infraestrutura.banco;

import java.sql.*;
import java.util.*;

/** Unidade de trabalho JDBC compartilhada pelos serviços de circulação.
 * A linha de controle serializa as alterações, inclusive entre instâncias da aplicação.
 * É uma escolha deliberada para o volume de um sistema de biblioteca em console.
 */
public final class Banco {
    @FunctionalInterface public interface Trabalho<T> { T executar() throws SQLException; }
    @FunctionalInterface public interface Mapeador<T> { T mapear(ResultSet r) throws SQLException; }
    private final FabricaConexoes fabrica;
    private final ThreadLocal<Connection> atual = new ThreadLocal<>();
    public Banco(FabricaConexoes fabrica) { this.fabrica = fabrica; }
    public FabricaConexoes getFabrica() { return fabrica; }

    public <T> T transacao(Trabalho<T> trabalho) throws SQLException {
        if (atual.get() != null) return trabalho.executar();
        try (var c = fabrica.abrirConexao()) {
            c.setAutoCommit(false);
            atual.set(c);
            try {
                try (var s = c.prepareStatement("SELECT id FROM controle_operacoes WHERE id=1 FOR UPDATE"); var r = s.executeQuery()) {
                    if (!r.next()) throw new SQLException("Controle de operações não inicializado.");
                }
                T resultado = trabalho.executar();
                c.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e;
            } finally { atual.remove(); }
        }
    }
    private PreparedStatement preparar(String sql, Object... valores) throws SQLException {
        if (atual.get() == null) throw new IllegalStateException("Operação fora de transação.");
        var s = atual.get().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        for (int i=0; i<valores.length; i++) s.setObject(i+1, valores[i]);
        return s;
    }
    public int atualizar(String sql, Object... valores) throws SQLException {
        try (var s = preparar(sql,valores)) { return s.executeUpdate(); }
    }
    public long inserir(String sql, Object... valores) throws SQLException {
        try (var s = preparar(sql,valores)) {
            s.executeUpdate();
            try (var r=s.getGeneratedKeys()) { if (!r.next()) throw new SQLException("ID não gerado."); return r.getLong(1); }
        }
    }
    public <T> List<T> ler(String sql, Mapeador<T> mapear, Object... valores) throws SQLException {
        try (var s=preparar(sql,valores); var r=s.executeQuery()) {
            List<T> itens=new ArrayList<>();
            while(r.next()) itens.add(mapear.mapear(r));
            return itens;
        }
    }
    public long contar(String sql, Object... valores) throws SQLException {
        return ler(sql,r->r.getLong(1),valores).getFirst();
    }
}
