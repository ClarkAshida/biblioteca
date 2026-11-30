package com.imd.ui;

import com.imd.exception.CredenciaisInvalidasException;
import com.imd.service.AutenticacaoService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.Scanner;

public final class ConsoleLogin {
    private static final int MAX_TENTATIVAS = 3;

    private final Scanner entrada;
    private final PrintStream saida;
    private final AutenticacaoService autenticacao;
    private boolean primeiraTela = true;

    public ConsoleLogin(Scanner entrada, PrintStream saida, AutenticacaoService autenticacao) {
        this.entrada = entrada; this.saida = saida; this.autenticacao = autenticacao;
    }

    private String ler(String campo) {
        saida.print(campo + ": ");
        return entrada.hasNextLine() ? entrada.nextLine().strip() : "0";
    }

    /** Devolve true se o login deu certo e false se a pessoa quis encerrar o sistema. */
    public boolean executar() {
        for (int tentativa = 1; tentativa <= MAX_TENTATIVAS; tentativa++) {
            Tela.limpar(saida);
            if (primeiraTela) {
                Tela.mostrarAbertura(saida);
                primeiraTela = false;
            }
            saida.println("Sistema de Biblioteca");
            saida.println("(digite 0 no e-mail para encerrar)\n");
            String email = ler("E-mail");
            if (email.equals("0")) return false;
            String senha = ler("Senha");
            try {
                var usuario = autenticacao.login(email, senha);
                saida.println("\nBem-vindo, " + usuario.getNome() + "!");
                Tela.pausar(entrada, saida);
                return true;
            } catch (CredenciaisInvalidasException e) {
                saida.println("\n" + e.getMessage() + " (tentativa " + tentativa + " de " + MAX_TENTATIVAS + ")");
            } catch (SQLException e) {
                saida.println("\nNão foi possível acessar o banco de dados: " + e.getMessage());
                Tela.pausar(entrada, saida);
                return false;
            }
            Tela.pausar(entrada, saida);
        }
        saida.println("\nNúmero máximo de tentativas atingido.");
        Tela.pausar(entrada, saida);
        return false;
    }
}
