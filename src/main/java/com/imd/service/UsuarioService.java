package com.imd.service;

import com.imd.enums.Perfil;
import com.imd.enums.Permissao;
import com.imd.exception.AcessoNegadoException;
import com.imd.exception.DadosInvalidosException;
import com.imd.exception.UsuarioNaoEncontradoException;
import com.imd.infraestrutura.seguranca.GeradorHash;
import com.imd.model.usuario.*;
import com.imd.repository.UsuarioRepository;

import java.sql.SQLException;
import java.util.List;

/** Regras de cadastro e gestão de usuários; não lê teclado nem imprime. */
public final class UsuarioService {
    private static final int TAMANHO_MINIMO_SENHA = 8;

    private final UsuarioRepository repository;

    public UsuarioService(UsuarioRepository repository) { this.repository = repository; }

    public long cadastrar(Usuario operador, String tipo, String nome, String email, String senha,
                          String matricula, String complemento) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        return repository.salvar(criar(null, tipo, nome, email, hashDe(senha), matricula, complemento));
    }

    public List<Usuario> listar(Usuario operador) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        return repository.listar();
    }

    public Usuario buscar(Usuario operador, long id) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        return buscarExistente(id);
    }

    public void editar(Usuario operador, long id, String nome, String email, String matricula,
                       String complemento) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        Usuario atual = buscarExistente(id);
        Usuario novo = criar(id, tipoDe(atual), nome, email, atual.getSenhaHash(), matricula, complemento);
        atual.getPerfis().forEach(novo::concederPerfil);
        repository.atualizar(novo);
    }

    public void remover(Usuario operador, long id) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        if (operador.getId() != null && operador.getId() == id) {
            throw new AcessoNegadoException("Você não pode excluir a própria conta.");
        }
        buscarExistente(id);
        repository.remover(id);
    }

    public void concederPerfilBibliotecario(Usuario operador, long id) throws SQLException {
        operador.exigirPermissao(Permissao.GERENCIAR_USUARIOS);
        if (operador.getId() != null && operador.getId() == id) {
            throw new AcessoNegadoException("Você não pode conceder perfil a si mesmo.");
        }
        Usuario alvo = buscarExistente(id);
        if (alvo.temPerfil(Perfil.BIBLIOTECARIO)) {
            throw new DadosInvalidosException("O usuário já é bibliotecário.");
        }
        alvo.concederPerfil(Perfil.BIBLIOTECARIO);
        repository.atualizar(alvo);
    }

    /** Cria o primeiro bibliotecário quando não há nenhum usuário; sem ele ninguém consegue entrar. */
    public boolean garantirBibliotecarioInicial(String nome, String email, String senha, String matricula)
        throws SQLException {
        if (!repository.listar().isEmpty()) return false;
        repository.salvar(criar(null, "BIBLIOTECARIO", nome, email, hashDe(senha), matricula, null));
        return true;
    }

    private Usuario buscarExistente(long id) throws SQLException {
        return repository.buscarPorId(id)
            .orElseThrow(() -> new UsuarioNaoEncontradoException("Usuário não encontrado."));
    }

    private Usuario criar(Long id, String tipo, String nome, String email, String senhaHash,
                          String matricula, String complemento) {
        String emailNormalizado = email == null ? null : email.trim().toLowerCase();
        return switch (String.valueOf(tipo)) {
            case "ALUNO" -> new Aluno(id, nome, emailNormalizado, senhaHash, matricula, complemento);
            case "PROFESSOR" -> new Professor(id, nome, emailNormalizado, senhaHash, matricula, complemento);
            case "BIBLIOTECARIO" -> new Bibliotecario(id, nome, emailNormalizado, senhaHash, matricula);
            default -> throw new DadosInvalidosException("Tipo de usuário inválido.");
        };
    }

    private String tipoDe(Usuario u) {
        return u instanceof Aluno ? "ALUNO" : u instanceof Professor ? "PROFESSOR" : "BIBLIOTECARIO";
    }

    private String hashDe(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new DadosInvalidosException("A senha deve ter ao menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
        return GeradorHash.gerar(senha);
    }
}
