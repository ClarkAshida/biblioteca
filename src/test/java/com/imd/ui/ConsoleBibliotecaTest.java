package com.imd.ui;

import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.infraestrutura.banco.InicializadorBanco;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleBibliotecaTest {
    @BeforeEach void prepararBanco() throws Exception {
        new InicializadorBanco(FabricaConexoes.padrao()).inicializar();
    }

    private String executar(String roteiro) {
        var buffer = new ByteArrayOutputStream();
        try (var entrada = new Scanner(roteiro); var saida = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleBiblioteca(entrada, saida).executar();
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test void navegaMenusTrataEntradasInvalidasERetorna() {
        String roteiro = """
                admin@biblioteca.com
                admin123

                999

                2
                1

                0
                3
                1

                0
                0
                """;
        String saida = executar(roteiro);
        assertTrue(saida.contains("Opção inválida"));
        assertTrue(saida.contains("Consultar materiais e disponibilidade"));
        assertTrue(saida.contains("será conectada pelo responsável"));
        assertTrue(saida.contains("Até logo"));
    }

    @Test void terminoDaEntradaNoSubmenuNaoTravaNavegacao() {
        String saida = executar("admin@biblioteca.com\nadmin123\n\n2\n");
        assertTrue(saida.contains("Até logo"));
    }

    @Test void todosOsModulosPermitemVoltarSemExecutarFuncaoPendente() {
        String roteiro = """
                admin@biblioteca.com
                admin123

                1
                0
                3
                0
                4
                0
                5
                0
                6
                0
                9
                0
                """;
        String saida = executar(roteiro);
        assertTrue(saida.contains("logout"));
        assertTrue(saida.contains("Consultar fila de espera"));
        assertTrue(saida.contains("Realizar check-in"));
        assertTrue(saida.contains("Utilização dos e-books"));
    }
}