package com.imd.repository;

import com.imd.enums.Perfil;
import com.imd.exception.EmailJaCadastradoException;
import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.model.usuario.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Persistência de usuários; não realiza login nem regras de permissão. */
public final class UsuarioRepository {
    private static final int VIOLACAO_UNICIDADE = 23505;

    private final FabricaConexoes fabrica;

    public UsuarioRepository(FabricaConexoes fabrica) { this.fabrica = fabrica; }

    public long salvar(Usuario u) throws SQLException {
        String sql = "INSERT INTO usuarios(tipo,nome,email,senha_hash,perfis,matricula,curso,departamento) VALUES (?,?,?,?,?,?,?,?)";
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            preencher(s, u);
            s.executeUpdate();
            try (var ids = s.getGeneratedKeys()) { ids.next(); return ids.getLong(1); }
        } catch (SQLException e) {
            throw verificarUnicidade(e);
        }
    }

    public void atualizar(Usuario u) throws SQLException {
        String sql = "UPDATE usuarios SET tipo=?,nome=?,email=?,senha_hash=?,perfis=?,matricula=?,curso=?,departamento=? WHERE id=?";
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement(sql)) {
            preencher(s, u);
            s.setLong(9, u.getId());
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Usuário não encontrado.");
        } catch (SQLException e) {
            throw verificarUnicidade(e);
        }
    }

    public void remover(long id) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("DELETE FROM usuarios WHERE id=?")) {
            s.setLong(1, id);
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Usuário não encontrado.");
        }
    }

    public Optional<Usuario> buscarPorId(long id) throws SQLException {
        return buscarUm("SELECT * FROM usuarios WHERE id=?", id);
    }

    public Optional<Usuario> buscarPorEmail(String email) throws SQLException {
        return buscarUm("SELECT * FROM usuarios WHERE email=?", email);
    }

    public List<Usuario> listar() throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM usuarios ORDER BY nome");
             var r = s.executeQuery()) {
            List<Usuario> usuarios = new ArrayList<>();
            while (r.next()) usuarios.add(mapear(r));
            return usuarios;
        }
    }

    private Optional<Usuario> buscarUm(String sql, Object parametro) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement(sql)) {
            s.setObject(1, parametro);
            try (var r = s.executeQuery()) { return r.next() ? Optional.of(mapear(r)) : Optional.empty(); }
        }
    }

    private void preencher(PreparedStatement s, Usuario u) throws SQLException {
        var leitor = (Leitor) u;
        String tipo = u instanceof Aluno ? "ALUNO" : u instanceof Professor ? "PROFESSOR" : "BIBLIOTECARIO";
        String perfis = u.getPerfis().stream().map(Enum::name).collect(Collectors.joining(","));
        s.setString(1, tipo);
        s.setString(2, u.getNome());
        s.setString(3, u.getEmail());
        s.setString(4, u.getSenhaHash());
        s.setString(5, perfis);
        s.setString(6, leitor.getMatricula());
        s.setString(7, u instanceof Aluno a ? a.getCurso() : null);
        s.setString(8, u instanceof Professor p ? p.getDepartamento() : null);
    }

    private Usuario mapear(ResultSet r) throws SQLException {
        long id = r.getLong("id");
        String nome = r.getString("nome"), email = r.getString("email");
        String hash = r.getString("senha_hash"), matricula = r.getString("matricula");

        Usuario usuario = switch (r.getString("tipo")) {
            case "ALUNO" -> new Aluno(id, nome, email, hash, matricula, r.getString("curso"));
            case "PROFESSOR" -> new Professor(id, nome, email, hash, matricula, r.getString("departamento"));
            case "BIBLIOTECARIO" -> new Bibliotecario(id, nome, email, hash, matricula);
            default -> throw new SQLException("Tipo de usuário desconhecido: " + r.getString("tipo"));
        };
        for (String perfil : r.getString("perfis").split(",")) usuario.concederPerfil(Perfil.valueOf(perfil.trim()));
        return usuario;
    }

    /** E-mail ou matrícula repetidos viram exceção do domínio; o resto segue como SQLException. */
    private SQLException verificarUnicidade(SQLException e) {
        if (e.getErrorCode() == VIOLACAO_UNICIDADE) {
            throw new EmailJaCadastradoException("E-mail ou matrícula já cadastrados.");
        }
        return e;
    }
}
