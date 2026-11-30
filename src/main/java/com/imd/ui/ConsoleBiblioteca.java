package com.imd.ui;

import com.imd.enums.Permissao;
import com.imd.model.usuario.Usuario;
import com.imd.repository.UsuarioRepository;
import com.imd.service.AutenticacaoService;
import com.imd.service.UsuarioService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.List;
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

    /**
     * Opção do menu principal. Permissão nula significa que todo usuário logado vê a opção.
     * O número exibido NÃO fica na opção: ele é a posição na lista já filtrada.
     */
    private record Opcao(String titulo, Permissao permissao, Runnable acao) {
        boolean visivelPara(Usuario usuario) {
            return permissao == null || usuario.temPermissao(permissao);
        }
    }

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
            var opcoes = opcoesDoUsuario();
            Tela.limpar(saida);
            mostrarMenu(opcoes);
            String escolha = lerOpcao();
            switch (escolha) {
                case "0" -> { saida.println("Até logo!"); return; }
                case "9" -> autenticacao.logout();
                default -> executarOpcao(opcoes, escolha);
            }
        }
    }

    /** Monta o menu só com o que o usuário logado pode usar, na ordem de exibição. */
    private List<Opcao> opcoesDoUsuario() {
        Usuario u = autenticacao.getUsuarioLogado();
        return List.of(
            new Opcao("Usuários", Permissao.GERENCIAR_USUARIOS,
                () -> new ConsoleUsuarios(entrada, saida, autenticacao, usuarioService).executar()),
            new Opcao("Acervo e disponibilidade", null,
                () -> new ConsoleAcervo(entrada, saida, acervo, u).executar()),
            new Opcao("Empréstimos e multas", null,
                () -> new ConsoleCirculacao(entrada, saida, emprestimos, acervo, u).executar(false)),
            new Opcao("Reservas de materiais", null,
                () -> new ConsoleCirculacao(entrada, saida, emprestimos, acervo, u).executar(true)),
            new Opcao("Salas de estudo", null,
                () -> new ConsoleSalas(entrada, saida, salaService, u).executar()),
            new Opcao("Relatórios", Permissao.GERAR_RELATORIOS,
                () -> new ConsoleRelatorios(entrada, saida, acervo.getBanco()).executar(u))
        ).stream().filter(o -> o.visivelPara(u)).toList();
    }

    /** Traduz o número digitado pela posição na lista exibida, nunca por número fixo. */
    private void executarOpcao(List<Opcao> opcoes, String escolha) {
        if (escolha.matches("\\d{1,3}")) {
            int posicao = Integer.parseInt(escolha);
            if (posicao >= 1 && posicao <= opcoes.size()) {
                opcoes.get(posicao - 1).acao().run();
                return;
            }
        }
        opcaoInvalida();
    }

    private void prepararUsuarioInicial() {
        try {
            usuarioService.garantirBibliotecarioInicial("Administrador", "admin@biblioteca.com", "admin123", "0001");
        } catch (SQLException e) {
            saida.println("Não foi possível preparar o usuário inicial: " + e.getMessage());
        }
    }

    private void mostrarMenu(List<Opcao> opcoes) {
        saida.println("Sistema de Biblioteca — logado como " + autenticacao.getUsuarioLogado().getNome() + "\n");
        for (int i = 0; i < opcoes.size(); i++) {
            saida.println((i + 1) + " - " + opcoes.get(i).titulo());
        }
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
