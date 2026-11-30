package com.imd.service;

import com.imd.exception.AcessoNegadoException;
import com.imd.exception.CredenciaisInvalidasException;
import com.imd.model.usuario.Usuario;
import com.imd.repository.UsuarioRepository;

import java.sql.SQLException;

public final class AutenticacaoService {
    private final UsuarioRepository usuarios;
    private Usuario usuarioLogado;

    public AutenticacaoService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Usuario login(String email, String senha) throws SQLException {
        if (email == null || email.isBlank() || senha == null || senha.isBlank()) {
            throw new CredenciaisInvalidasException();
        }
        // A mesma exceção vale para e-mail inexistente e senha errada,
        // para não revelar quais e-mails estão cadastrados.
        usuarioLogado = usuarios.buscarPorEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
            .filter(u -> u.autenticar(senha))
            .orElseThrow(CredenciaisInvalidasException::new);
        return usuarioLogado;
    }

    public void logout() {
        usuarioLogado = null;
    }

    public boolean estaLogado() {
        return usuarioLogado != null;
    }

    public Usuario getUsuarioLogado() {
        if (usuarioLogado == null) {
            throw new AcessoNegadoException("Nenhum usuário logado.");
        }
        return usuarioLogado;
    }
}
