package com.imd.ui;

import com.imd.enums.Permissao;
import com.imd.repository.UsuarioRepository;
import com.imd.service.AutenticacaoService;
import com.imd.service.UsuarioService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.Scanner;

public final class ConsoleBiblioteca {
    private final Scanner entrada;
    private final PrintStream saida;
    private final com.imd.service.AcervoService acervo;
    private final UsuarioRepository usuarios = new UsuarioRepository(
        com.imd.infraestrutura.banco.FabricaConexoes.padrao());
    private final AutenticacaoService autenticacao = new AutenticacaoService(usuarios);
    private final UsuarioService usuarioService = new UsuarioService(usuarios);
    private final com.imd.repository.SalaRepository salasRepository = new com.imd.repository.SalaRepository(
        com.imd.infraestrutura.banco.FabricaConexoes.padrao());
    private final com.imd.service.SalaService salaService = new com.imd.service.SalaService(salasRepository);

    public ConsoleBiblioteca(Scanner entrada, PrintStream saida) {
        this(entrada, saida, new com.imd.service.AcervoService(new com.imd.repository.AcervoRepository(
            com.imd.infraestrutura.banco.FabricaConexoes.padrao())));
    }

    public ConsoleBiblioteca(Scanner entrada, PrintStream saida, com.imd.service.AcervoService acervo) {
        this.entrada = entrada;
        this.saida = saida;
        this.acervo = acervo;
    }

    public void executar() {
        prepararUsuarioInicial();
        var login = new ConsoleLogin(entrada, saida, autenticacao);
        while (true) {
            if (!autenticacao.estaLogado() && !login.executar()) {
                Tela.limpar(saida);
                saida.println("Até logo!");
                return;
            }
            Tela.limpar(saida);
            mostrarMenu();
            switch (lerOpcao()) {
                case "0" -> { saida.println("Até logo!"); return; }
                case "9" -> autenticacao.logout();
                case "1" -> {
                    if (permitido(Permissao.GERENCIAR_USUARIOS)) {
                        new ConsoleUsuarios(entrada, saida, autenticacao, usuarioService).executar();
                    } else opcaoInvalida();
                }
                case "2" -> new ConsoleAcervo(entrada, saida, acervo, autenticacao.getUsuarioLogado()).executar();
                case "3" -> menuPendente("Empréstimos e multas", "Emprestar material", "Devolver livro físico",
                    "Revogar acesso de e-book", "Renovar empréstimo", "Consultar empréstimos e multas", "Quitar multa");
                case "4" -> menuPendente("Reservas de materiais", "Solicitar reserva", "Consultar fila de espera", "Cancelar reserva");
                case "5" -> new ConsoleSalas(entrada, saida, salaService, autenticacao.getUsuarioLogado()).executar();
                case "6" -> {
                    if (permitido(Permissao.GERAR_RELATORIOS)) {
                        menuPendente("Relatórios", "Atrasos e multas", "Ocupação das salas", "Utilização dos e-books");
                    } else opcaoInvalida();
                }
                default -> opcaoInvalida();
            }
        }
    }

    private void prepararUsuarioInicial() {
        try {
            usuarioService.garantirBibliotecarioInicial("Administrador", "admin@biblioteca.com", "admin123", "0001");
        } catch (SQLException e) {
            saida.println("Não foi possível preparar o usuário inicial: " + e.getMessage());
        }
    }

    private boolean permitido(Permissao permissao) {
        return autenticacao.getUsuarioLogado().temPermissao(permissao);
    }

    private void mostrarMenu() {
        saida.println("Sistema de Biblioteca — logado como " + autenticacao.getUsuarioLogado().getNome() + "\n");
        if (permitido(Permissao.GERENCIAR_USUARIOS)) saida.println("1 - Usuários");
        saida.println("""
                2 - Acervo e disponibilidade
                3 - Empréstimos e multas
                4 - Reservas de materiais
                5 - Salas de estudo""");
        if (permitido(Permissao.GERAR_RELATORIOS)) saida.println("6 - Relatórios");
        saida.println("""
                9 - Sair da conta (logout)
                0 - Encerrar o sistema
                """);
    }

    private void opcaoInvalida() {
        saida.println("Opção inválida. Escolha uma das opções exibidas.");
        Tela.pausar(entrada, saida);
    }

    private void menuPendente(String titulo, String... operacoes) {
        while (true) {
            Tela.limpar(saida);
            saida.println(titulo);
            for (int i = 0; i < operacoes.length; i++) {
                saida.printf("%d - %s (em desenvolvimento)%n", i + 1, operacoes[i]);
            }
            saida.println("0 - Voltar");
            String opcao = lerOpcao();
            if (opcao.equals("0")) return;
            try {
                int indice = Integer.parseInt(opcao) - 1;
                if (indice < 0 || indice >= operacoes.length) saida.println("Opção inválida.");
                else saida.println("Esta funcionalidade será conectada pelo responsável pelo módulo.");
            } catch (NumberFormatException e) {
                saida.println("Opção inválida.");
            }
            Tela.pausar(entrada, saida);
        }
    }

    private String lerOpcao() {
        saida.print("Opção: ");
        return entrada.hasNextLine() ? entrada.nextLine().strip() : "0";
    }
}
