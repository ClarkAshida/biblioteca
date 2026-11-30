package com.imd.ui;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleBibliotecaTest {
    private String executar(String roteiro) {
        var buffer = new ByteArrayOutputStream();
        try (var entrada = new Scanner(roteiro); var saida = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            var fabrica=new com.imd.infraestrutura.banco.FabricaConexoes("jdbc:h2:mem:"+java.util.UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa","");
            try { new com.imd.infraestrutura.banco.InicializadorBanco(fabrica).inicializar(); }
            catch(java.sql.SQLException e) { throw new IllegalStateException(e); }
            var acervo=new com.imd.service.AcervoService(new com.imd.repository.AcervoRepository(fabrica));
            new ConsoleBiblioteca(entrada, saida,acervo).executar();
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test void navegaMenusTrataEntradasInvalidasERetorna() {
        String saida = executar("admin@biblioteca.com\nadmin123\n\nx\n\n2\nabc\n\n999\n\n1\n\n0\n0\n");
        assertTrue(saida.contains("Opção inválida"));
        assertTrue(saida.contains("Consultar materiais e disponibilidade"));
        assertTrue(saida.contains("Nenhum material cadastrado"));
        assertTrue(saida.contains("Até logo"));
    }

    @Test void terminoDaEntradaNoSubmenuNaoTravaNavegacao() {
        String saida = executar("admin@biblioteca.com\nadmin123\n\n2\n");
        assertTrue(saida.contains("Até logo"));
    }

    @Test void todosOsModulosPermitemVoltar() {
        String saida = executar("admin@biblioteca.com\nadmin123\n\n1\n0\n3\n0\n4\n0\n5\n0\n6\n0\n0\n");
        assertTrue(saida.contains("Usuários"));
        assertTrue(saida.contains("Consultar fila de espera"));
        assertTrue(saida.contains("Realizar check-in"));
        assertTrue(saida.contains("Utilização dos e-books"));
        assertFalse(saida.contains("em desenvolvimento"));
    }

    @Test void credenciaisInvalidasNaoAbremMenu() {
        String saida=executar("admin@biblioteca.com\nerrada\n\n0\n");
        assertFalse(saida.contains("logado como"));
        assertTrue(saida.contains("Até logo"));
    }

    @Test void fluxoDigitalCompletoPeloConsoleComRelatorioELogout() {
        String hoje=java.time.LocalDate.now().toString();
        String saida=executar("admin@biblioteca.com\nadmin123\n\n2\n3\nDigital\nAutor\n123\n1\n\n0\n3\n1\n1\n1\n\n2\n1\n\n3\n1\n\n4\n1\n\n0\n6\n3\n"+hoje+"\n"+hoje+"\n\n0\n9\n0\n");
        assertTrue(saida.contains("E-book cadastrado"),saida);
        assertTrue(saida.contains("Empréstimo realizado"),saida);
        assertTrue(saida.contains("Empréstimo renovado"),saida);
        assertTrue(saida.contains("Acesso digital encerrado"),saida);
        assertTrue(saida.contains("Empréstimos no período: 1"),saida);
        assertTrue(saida.contains("Ainda ativos: 0"),saida);
        assertFalse(saida.contains("Não foi possível"),saida);
    }
}
