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
    private final UsuarioRepository usuarios;
    private final AutenticacaoService autenticacao;
    private final UsuarioService usuarioService;
    private final com.imd.service.SalaService salaService;
    private final com.imd.service.EmprestimoMultaService emprestimos;

    public ConsoleBiblioteca(Scanner entrada, PrintStream saida) {
        this(entrada, saida, new com.imd.service.AcervoService(new com.imd.repository.AcervoRepository(
            com.imd.infraestrutura.banco.FabricaConexoes.padrao())));
    }

    public ConsoleBiblioteca(Scanner entrada, PrintStream saida, com.imd.service.AcervoService acervo) {
        this.entrada = entrada;
        this.saida = saida;
        this.acervo = acervo;
        var fabrica=acervo.getBanco().getFabrica();
        usuarios=new UsuarioRepository(fabrica);
        autenticacao=new AutenticacaoService(usuarios);
        usuarioService=new UsuarioService(usuarios);
        salaService=new com.imd.service.SalaService(new com.imd.repository.SalaRepository(fabrica));
        emprestimos=new com.imd.service.EmprestimoMultaService(acervo);
    }

    public void executar() {
        try(var rotinas=new com.imd.service.RotinasBiblioteca(emprestimos,salaService,saida)) {
            rotinas.iniciar(); executarSessao();
        }
    }

    private void executarSessao() {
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
                case "3" -> new ConsoleCirculacao(entrada,saida,emprestimos,acervo,autenticacao.getUsuarioLogado()).executar(false);
                case "4" -> new ConsoleCirculacao(entrada,saida,emprestimos,acervo,autenticacao.getUsuarioLogado()).executar(true);
                case "5" -> new ConsoleSalas(entrada, saida, salaService, autenticacao.getUsuarioLogado()).executar();
                case "6" -> {
                    if (permitido(Permissao.GERAR_RELATORIOS)) {
                        new ConsoleRelatorios(entrada,saida,acervo.getBanco()).executar(autenticacao.getUsuarioLogado());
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

    private String lerOpcao() {
        saida.print("Opção: ");
        return entrada.hasNextLine() ? entrada.nextLine().strip() : "0";
    }
}
