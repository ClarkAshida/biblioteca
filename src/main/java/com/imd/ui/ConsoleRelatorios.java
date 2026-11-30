package com.imd.ui;

import com.imd.enums.Permissao;
import com.imd.infraestrutura.banco.Banco;
import com.imd.model.relatorio.*;
import com.imd.model.usuario.Usuario;
import java.io.PrintStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

public final class ConsoleRelatorios {
    private final Scanner entrada;
    private final PrintStream saida;
    private final Banco banco;
    public ConsoleRelatorios(Scanner entrada,PrintStream saida,Banco banco) { this.entrada=entrada;this.saida=saida;this.banco=banco; }
    private String ler(String campo) { saida.print(campo+": ");if(!entrada.hasNextLine())throw new NoSuchElementException();return entrada.nextLine().strip(); }
    public void executar(Usuario usuario) {
        usuario.exigirPermissao(Permissao.GERAR_RELATORIOS);
        while(true) {
            Tela.limpar(saida);saida.println("Relatórios\n1 - Atrasos e multas\n2 - Ocupação das salas\n3 - Utilização dos e-books\n0 - Voltar");
            try {
                String opcao=ler("Opção");if(opcao.equals("0"))return;
                Relatorio relatorio=switch(opcao) {
                    case "1" -> new RelatorioAtrasosMultas(banco.getFabrica());
                    case "2" -> new RelatorioOcupacaoSalas(banco);
                    case "3" -> new RelatorioUtilizacaoEbooks(banco);
                    default -> throw new IllegalArgumentException("Opção inválida.");
                };
                var inicio=LocalDate.parse(ler("Data inicial (AAAA-MM-DD)"));var fim=LocalDate.parse(ler("Data final (AAAA-MM-DD)"));
                saida.println(relatorio.gerar(inicio,fim));
            } catch(NoSuchElementException e) { return;
            } catch(DateTimeParseException e) { saida.println("Data inválida. Use AAAA-MM-DD.");
            } catch(IllegalArgumentException | IllegalStateException e) { saida.println(e.getMessage()); }
            Tela.pausar(entrada,saida);
        }
    }
}
