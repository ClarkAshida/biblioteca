package com.imd.repository.jdbc;

import com.imd.enums.StatusMulta;
import com.imd.infraestrutura.banco.FabricaConexoes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MultaRepository {

    private final FabricaConexoes fabrica;

    public MultaRepository(FabricaConexoes fabrica) {
        this.fabrica = fabrica;
    }

    public long salvar(long emprestimoId, double valor, int diasAtraso, StatusMulta status) throws SQLException {
        String sql = "INSERT INTO multas(emprestimo_id, valor, dias_atraso, status) VALUES (?, ?, ?, ?)";
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            s.setLong(1, emprestimoId);
            s.setDouble(2, valor);
            s.setInt(3, diasAtraso);
            s.setString(4, status.name());
            s.executeUpdate();
            try (ResultSet keys = s.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("Falha ao obter ID gerado para multa.");
            }
        }
    }

    public void atualizarStatus(long multaId, StatusMulta status) throws SQLException {
        String sql = "UPDATE multas SET status = ? WHERE id = ?";
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, status.name());
            s.setLong(2, multaId);
            if (s.executeUpdate() == 0) {
                throw new IllegalArgumentException("Multa não encontrada: " + multaId);
            }
        }
    }

    public Optional<RegistroMulta> buscarPorId(long multaId) throws SQLException {
        String sql = """
                SELECT m.id, m.emprestimo_id, e.leitor_id, m.valor, m.dias_atraso, m.status
                FROM multas m
                JOIN emprestimos e ON e.id = m.emprestimo_id
                WHERE m.id = ?
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, multaId);
            try (ResultSet r = s.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapear(r));
            }
        }
    }

    public List<RegistroMulta> listarPorLeitor(long leitorId) throws SQLException {
        String sql = """
                SELECT m.id, m.emprestimo_id, e.leitor_id, m.valor, m.dias_atraso, m.status
                FROM multas m
                JOIN emprestimos e ON e.id = m.emprestimo_id
                WHERE e.leitor_id = ?
                ORDER BY m.id DESC
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, leitorId);
            try (ResultSet r = s.executeQuery()) {
                List<RegistroMulta> lista = new ArrayList<>();
                while (r.next()) {
                    lista.add(mapear(r));
                }
                return lista;
            }
        }
    }

    public boolean possuiMultaPendente(long leitorId) throws SQLException {
        String sql = """
                SELECT 1
                FROM multas m
                JOIN emprestimos e ON e.id = m.emprestimo_id
                WHERE e.leitor_id = ? AND m.status = 'PENDENTE'
                LIMIT 1
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, leitorId);
            try (ResultSet r = s.executeQuery()) {
                return r.next();
            }
        }
    }

    private RegistroMulta mapear(ResultSet r) throws SQLException {
        return new RegistroMulta(
                r.getLong("id"),
                r.getLong("emprestimo_id"),
                r.getLong("leitor_id"),
                r.getDouble("valor"),
                r.getInt("dias_atraso"),
                StatusMulta.valueOf(r.getString("status"))
        );
    }

    public record RegistroMulta(
            long id,
            long emprestimoId,
            long leitorId,
            double valor,
            int diasAtraso,
            StatusMulta status
    ) {}
}