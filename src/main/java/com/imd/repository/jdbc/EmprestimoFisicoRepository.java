package com.imd.repository.jdbc;

import com.imd.enums.StatusEmprestimo;
import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.model.acervo.Exemplar;
import com.imd.model.acervo.LivroFisico;
import com.imd.model.emprestimo.EmprestimoFisico;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class EmprestimoFisicoRepository {

    private final FabricaConexoes fabrica;

    public EmprestimoFisicoRepository(FabricaConexoes fabrica) {
        this.fabrica = Objects.requireNonNull(fabrica, "FabricaConexoes não pode ser nula.");
    }

    public long salvar(EmprestimoFisico emprestimo, LocalDate dataPrevista) throws SQLException {
        Objects.requireNonNull(emprestimo, "Empréstimo não pode ser nulo.");
        Objects.requireNonNull(dataPrevista, "Data prevista não pode ser nula.");
        if (emprestimo.getLeitor() == null || emprestimo.getLeitor().getId() == null) {
            throw new IllegalArgumentException("Leitor do empréstimo é obrigatório.");
        }
        if (emprestimo.getMaterial() == null || emprestimo.getMaterial().getId() == null) {
            throw new IllegalArgumentException("Material do empréstimo é obrigatório.");
        }
        if (emprestimo.getExemplar() == null || emprestimo.getExemplar().getCodigo() == null || emprestimo.getExemplar().getCodigo().isBlank()) {
            throw new IllegalArgumentException("Exemplar do empréstimo é obrigatório.");
        }
        if (emprestimo.getDataInicio() == null) {
            throw new IllegalArgumentException("Data de início do empréstimo é obrigatória.");
        }
        if (emprestimo.getStatus() == null) {
            throw new IllegalArgumentException("Status do empréstimo é obrigatório.");
        }

        String sql = """
                INSERT INTO emprestimos(tipo, leitor_id, material_id, exemplar_codigo, data_inicio, data_prevista, data_encerramento, status)
                VALUES ('FISICO', ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            s.setLong(1, emprestimo.getLeitor().getId());
            s.setLong(2, emprestimo.getMaterial().getId());
            s.setString(3, emprestimo.getExemplar().getCodigo().trim());
            s.setDate(4, Date.valueOf(emprestimo.getDataInicio()));
            s.setDate(5, Date.valueOf(dataPrevista));
            s.setDate(6, emprestimo.getDataEncerramento() != null ? Date.valueOf(emprestimo.getDataEncerramento()) : null);
            s.setString(7, emprestimo.getStatus().name());
            s.executeUpdate();
            try (ResultSet keys = s.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("Falha ao obter ID gerado para empréstimo físico.");
            }
        }
    }

    public void atualizarEstado(long emprestimoId, LocalDate dataPrevista, LocalDate dataEncerramento, StatusEmprestimo status)
            throws SQLException {
        Objects.requireNonNull(dataPrevista, "Data prevista não pode ser nula.");
        Objects.requireNonNull(status, "Status do empréstimo não pode ser nulo.");

        String sql = """
                UPDATE emprestimos
                SET data_prevista = ?, data_encerramento = ?, status = ?
                WHERE id = ? AND tipo = 'FISICO'
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setDate(1, Date.valueOf(dataPrevista));
            s.setDate(2, dataEncerramento != null ? Date.valueOf(dataEncerramento) : null);
            s.setString(3, status.name());
            s.setLong(4, emprestimoId);
            if (s.executeUpdate() == 0) {
                throw new IllegalArgumentException("Empréstimo físico não encontrado: " + emprestimoId);
            }
        }
    }

    public Optional<RegistroEmprestimoFisico> buscarPorId(long id) throws SQLException {
        String sql = """
                SELECT e.id, e.leitor_id, e.material_id, e.exemplar_codigo,
                       e.data_inicio, e.data_prevista, e.data_encerramento, e.status,
                       m.titulo, m.autor, m.isbn, ex.emprestado
                FROM emprestimos e
                JOIN materiais m ON m.id = e.material_id
                JOIN exemplares ex ON ex.codigo = e.exemplar_codigo
                WHERE e.id = ? AND e.tipo = 'FISICO'
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, id);
            try (ResultSet r = s.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapearRegistro(r));
            }
        }
    }

    public List<RegistroEmprestimoFisico> listarPorLeitor(long leitorId) throws SQLException {
        String sql = """
                SELECT e.id, e.leitor_id, e.material_id, e.exemplar_codigo,
                       e.data_inicio, e.data_prevista, e.data_encerramento, e.status,
                       m.titulo, m.autor, m.isbn, ex.emprestado
                FROM emprestimos e
                JOIN materiais m ON m.id = e.material_id
                JOIN exemplares ex ON ex.codigo = e.exemplar_codigo
                WHERE e.leitor_id = ? AND e.tipo = 'FISICO'
                ORDER BY e.id DESC
                """;
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, leitorId);
            try (ResultSet r = s.executeQuery()) {
                List<RegistroEmprestimoFisico> lista = new ArrayList<>();
                while (r.next()) {
                    lista.add(mapearRegistro(r));
                }
                return lista;
            }
        }
    }

    public int contarEmprestimosAtivosPorLeitor(long leitorId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM emprestimos WHERE leitor_id = ? AND status = 'ATIVO' AND tipo = 'FISICO'";
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setLong(1, leitorId);
            try (ResultSet r = s.executeQuery()) {
                r.next();
                return r.getInt(1);
            }
        }
    }

    public void marcarExemplarEmprestado(String codigoExemplar, boolean emprestado) throws SQLException {
        if (codigoExemplar == null || codigoExemplar.isBlank()) {
            throw new IllegalArgumentException("Código do exemplar não pode ser vazio.");
        }

        String sql = "UPDATE exemplares SET emprestado = ? WHERE codigo = ?";
        try (Connection c = fabrica.abrirConexao();
             PreparedStatement s = c.prepareStatement(sql)) {
            s.setBoolean(1, emprestado);
            s.setString(2, codigoExemplar.trim());
            if (s.executeUpdate() == 0) {
                throw new IllegalArgumentException("Exemplar não encontrado: " + codigoExemplar.trim());
            }
        }
    }

    private RegistroEmprestimoFisico mapearRegistro(ResultSet r) throws SQLException {
        LivroFisico livro = new LivroFisico(
                r.getLong("material_id"),
                r.getString("titulo"),
                r.getString("autor"),
                r.getString("isbn")
        );
        Exemplar exemplar = new Exemplar(
                r.getString("exemplar_codigo"),
                livro,
                r.getBoolean("emprestado")
        );
        livro.adicionarExemplar(exemplar);

        Date inicio = r.getDate("data_inicio");
        Date prevista = r.getDate("data_prevista");
        Date enc = r.getDate("data_encerramento");

        return new RegistroEmprestimoFisico(
                r.getLong("id"),
                r.getLong("leitor_id"),
                exemplar,
                inicio != null ? inicio.toLocalDate() : null,
                prevista != null ? prevista.toLocalDate() : null,
                enc != null ? enc.toLocalDate() : null,
                StatusEmprestimo.valueOf(r.getString("status"))
        );
    }

    public record RegistroEmprestimoFisico(
            long id,
            long leitorId,
            Exemplar exemplar,
            LocalDate dataInicio,
            LocalDate dataPrevista,
            LocalDate dataEncerramento,
            StatusEmprestimo status
    ) {}
}