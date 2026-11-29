package com.imd.ui;

import com.imd.exception.BibliotecaException;
import com.imd.exception.CredenciaisInvalidasException;
import com.imd.model.usuario.*;
import com.imd.service.AutenticacaoService;
import com.imd.service.UsuarioService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.stream.Collectors;

public final class ConsoleUsuarios {
    private static final int MAX_TENTATIVAS = 3;

    private final Scanner entrada;
    private final PrintStream saida;
    private final AutenticacaoService autenticacao;
    private final UsuarioService service;

    public ConsoleUsuarios(Scanner entrada, PrintStream saida, AutenticacaoService autenticacao, UsuarioService service) {
        this.entrada = entrada; this.saida = saida; this.autenticacao = autenticacao; this.service = service;
    }

    private String ler(String campo) {
        saida.print(campo + ": ");
        if (!entrada.hasNextLine()) throw new NoSuchElementException();
        return entrada.nextLine().strip();
    }

    public void executar() {
        while (true) {
            saida.println(autenticacao.estaLogado()
                ? "\nLogado como: " + autenticacao.getUsuarioLogado().getNome()
                : "\nNenhum usuário logado.");
            saida.println("""
                    Usuários e acesso
                    1 - Login
                    2 - Logout
                    3 - Listar usuários
                    4 - Cadastrar usuário
                    5 - Editar usuário
                    6 - Excluir usuário
                    7 - Conceder perfil de bibliotecário
                    0 - Voltar
                    """);
            try {
                switch (ler("Opção")) {
                    case "0" -> { return; }
                    case "1" -> login();
                    case "2" -> logout();
                    case "3" -> listar();
                    case "4" -> cadastrar();
                    case "5" -> editar();
                    case "6" -> {
                        service.remover(autenticacao.getUsuarioLogado(), Long.parseLong(ler("ID")));
                        saida.println("Usuário excluído.");
                    }
                    case "7" -> {
                        service.concederPerfilBibliotecario(autenticacao.getUsuarioLogado(), Long.parseLong(ler("ID")));
                        saida.println("Perfil de bibliotecário concedido.");
                    }
                    default -> saida.println("Opção inválida.");
                }
            } catch (NoSuchElementException e) { return;
            } catch (IllegalArgumentException e) { saida.println("Entrada inválida: " + e.getMessage());
            } catch (BibliotecaException e) { saida.println(e.getMessage());
            } catch (SQLException e) {
                saida.println("Operação recusada pelo banco: verifique e-mail ou matrícula duplicados e vínculos com empréstimos e reservas.");
            }
        }
    }

    private void login() throws SQLException {
        for (int tentativa = 1; tentativa <= MAX_TENTATIVAS; tentativa++) {
            String email = ler("E-mail"), senha = ler("Senha");
            try {
                saida.println("Bem-vindo, " + autenticacao.login(email, senha).getNome() + "!");
                return;
            } catch (CredenciaisInvalidasException e) {
                saida.println(e.getMessage() + " (tentativa " + tentativa + " de " + MAX_TENTATIVAS + ")");
            }
        }
        saida.println("Número máximo de tentativas atingido.");
    }

    private void logout() {
        if (!autenticacao.estaLogado()) { saida.println("Nenhum usuário logado."); return; }
        autenticacao.logout();
        saida.println("Sessão encerrada.");
    }

    private void listar() throws SQLException {
        var usuarios = service.listar(autenticacao.getUsuarioLogado());
        if (usuarios.isEmpty()) saida.println("Nenhum usuário cadastrado.");
        for (Usuario u : usuarios) {
            String perfis = u.getPerfis().stream().map(Enum::name).collect(Collectors.joining(", "));
            saida.printf("%d | %s | %s | %s | perfis: %s%n", u.getId(), u.getNome(), u.getEmail(), nomeDoTipo(u), perfis);
        }
    }

    private void cadastrar() throws SQLException {
        String tipo = switch (ler("Tipo (1 - Aluno, 2 - Professor, 3 - Bibliotecário)")) {
            case "1" -> "ALUNO";
            case "2" -> "PROFESSOR";
            case "3" -> "BIBLIOTECARIO";
            default -> throw new IllegalArgumentException("Tipo inválido.");
        };
        String nome = ler("Nome"), email = ler("E-mail"), senha = ler("Senha"), matricula = ler("Matrícula");
        String complemento = tipo.equals("ALUNO") ? ler("Curso") : tipo.equals("PROFESSOR") ? ler("Departamento") : null;
        long id = service.cadastrar(autenticacao.getUsuarioLogado(), tipo, nome, email, senha, matricula, complemento);
        saida.println("Usuário cadastrado. ID: " + id);
    }

    private void editar() throws SQLException {
        var operador = autenticacao.getUsuarioLogado();
        long id = Long.parseLong(ler("ID"));
        Usuario atual = service.buscar(operador, id);
        String nome = ler("Nome"), email = ler("E-mail"), matricula = ler("Matrícula");
        String complemento = atual instanceof Aluno ? ler("Curso") : atual instanceof Professor ? ler("Departamento") : null;
        service.editar(operador, id, nome, email, matricula, complemento);
        saida.println("Usuário atualizado.");
    }

    private String nomeDoTipo(Usuario u) {
        return u instanceof Aluno ? "Aluno" : u instanceof Professor ? "Professor" : "Bibliotecário";
    }
}
