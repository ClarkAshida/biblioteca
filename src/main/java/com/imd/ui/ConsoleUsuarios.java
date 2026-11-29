package com.imd.ui;

import com.imd.exception.BibliotecaException;
import com.imd.model.usuario.*;
import com.imd.service.AutenticacaoService;
import com.imd.service.UsuarioService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.stream.Collectors;

public final class ConsoleUsuarios {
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
            Tela.limpar(saida);
            saida.println("""
                    Usuários
                    1 - Listar usuários
                    2 - Cadastrar usuário
                    3 - Editar usuário
                    4 - Excluir usuário
                    5 - Conceder perfil de bibliotecário
                    0 - Voltar
                    """);
            try {
                String opcao = ler("Opção");
                if (opcao.equals("0")) return;
                saida.println();
                switch (opcao) {
                    case "1" -> listar();
                    case "2" -> cadastrar();
                    case "3" -> editar();
                    case "4" -> {
                        service.remover(autenticacao.getUsuarioLogado(), Long.parseLong(ler("ID")));
                        saida.println("Usuário excluído.");
                    }
                    case "5" -> {
                        service.concederPerfilBibliotecario(autenticacao.getUsuarioLogado(), Long.parseLong(ler("ID")));
                        saida.println("Perfil de bibliotecário concedido.");
                    }
                    default -> saida.println("Opção inválida.");
                }
            } catch (NoSuchElementException e) { return;
            } catch (NumberFormatException e) { saida.println("Entrada inválida: digite um número.");
            } catch (IllegalArgumentException e) { saida.println("Entrada inválida: " + e.getMessage());
            } catch (BibliotecaException e) { saida.println(e.getMessage());
            } catch (SQLException e) { saida.println("Erro no banco de dados: " + e.getMessage());
            }
            Tela.pausar(entrada, saida);
        }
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
