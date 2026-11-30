package com.imd.ui;

import com.imd.infraestrutura.banco.*;
import com.imd.model.usuario.Usuario;
import com.imd.repository.*;
import com.imd.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleRegressoesTest {
    private AcervoService acervo;
    private SalaService salas;
    private Usuario admin;
    private Usuario ana;

    @BeforeEach void preparar() throws Exception {
        var fabrica = new FabricaConexoes("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new InicializadorBanco(fabrica).inicializar();
        new CargaInicial(fabrica).carregar();
        acervo = new AcervoService(new AcervoRepository(fabrica));
        salas = new SalaService(new SalaRepository(fabrica));
        var usuarios = new UsuarioRepository(fabrica);
        admin = usuarios.buscarPorEmail("admin@biblioteca.com").orElseThrow();
        ana = usuarios.buscarPorEmail("ana@biblioteca.com").orElseThrow();
    }

    private String executarBiblioteca(String roteiro) {
        var buffer = new ByteArrayOutputStream();
        try (var entrada = new Scanner(roteiro);
             var saida = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleBiblioteca(entrada, saida, acervo).executar();
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private String executarSalas(Usuario usuario, String roteiro) {
        var buffer = new ByteArrayOutputStream();
        try (var entrada = new Scanner(roteiro);
             var saida = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleSalas(entrada, saida, salas, usuario).executar();
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test void reservaDuplicadaMostraRecusaEMantemNavegacao() throws Exception {
        new EmprestimoMultaService(acervo).emprestar(admin, 2, 8);
        String saida = executarBiblioteca("ana@biblioteca.com\naluno123\n\n4\n1\n8\n\n1\n8\n\n2\n\n0\n0\n");
        assertTrue(saida.contains("já possui uma reserva ativa"), saida);
        assertTrue(saida.contains("AGUARDANDO"), saida);
        assertTrue(saida.contains("Até logo"), saida);
        assertEquals(1, acervo.getReservas().consultarPorLeitor(ana.getId()).size());
    }

    @Test void reservarMaterialLivreNaoEncerraPrograma() {
        String saida = executarBiblioteca("ana@biblioteca.com\naluno123\n\n4\n1\n1\n\n2\n\n0\n0\n");
        assertTrue(saida.contains("Material disponível: realize o empréstimo"), saida);
        assertTrue(saida.contains("Nenhuma reserva encontrada"), saida);
        assertTrue(saida.contains("Até logo"), saida);
    }

    @Test void cancelarReservaInexistenteNaoEncerraPrograma() {
        String saida = executarBiblioteca("ana@biblioteca.com\naluno123\n\n4\n4\n999\n\n2\n\n0\n0\n");
        assertTrue(saida.contains("Reserva 999 não encontrada"), saida);
        assertTrue(saida.contains("Nenhuma reserva encontrada"), saida);
        assertTrue(saida.contains("Até logo"), saida);
    }

    @Test void enterMantemTodosOsDadosDaSala() throws Exception {
        var antes = salas.consultar(1);
        String saida = executarSalas(admin, "4\n1\n\n\n\n\n0\n");
        var depois = salas.consultar(1);
        assertTrue(saida.contains("Sala atualizada"), saida);
        assertFalse(saida.contains("inválida"), saida);
        assertEquals(antes.getIdentificacao(), depois.getIdentificacao());
        assertEquals(antes.getCapacidade(), depois.getCapacidade());
        assertEquals(antes.getTempoMaximoPermanencia(), depois.getTempoMaximoPermanencia());
    }

    @Test void edicaoParcialMantemCamposDeixadosEmBranco() throws Exception {
        var antes = salas.consultar(1);
        String saida = executarSalas(admin, "4\n1\n\n8\n\n\n0\n");
        var depois = salas.consultar(1);
        assertTrue(saida.contains("Sala atualizada"), saida);
        assertEquals(8, depois.getCapacidade());
        assertEquals(antes.getIdentificacao(), depois.getIdentificacao());
        assertEquals(antes.getTempoMaximoPermanencia(), depois.getTempoMaximoPermanencia());
    }

    @Test void numeroInvalidoNaEdicaoNaoGravaAlteracaoParcial() throws Exception {
        var antes = salas.consultar(1);
        String saida = executarSalas(admin, "4\n1\nNome que não deve ser gravado\nx\n\n0\n");
        assertTrue(saida.contains("Entrada numérica inválida"), saida);
        assertEquals(antes.getIdentificacao(), salas.consultar(1).getIdentificacao());
        assertEquals(antes.getCapacidade(), salas.consultar(1).getCapacidade());
    }

    @Test void atualizaHorarioERemovePedindoSomenteOIntervaloEscolhido() throws Exception {
        String saida = executarSalas(admin, "7\n2\n1\n08:00\n18:00\n09:00\n17:00\n\n7\n3\n1\n09:00\n17:00\n\n2\n\n0\n");
        assertTrue(saida.contains("Horário atualizado"), saida);
        assertTrue(saida.contains("Horário removido"), saida);
        assertTrue(saida.contains("Sala 01"), saida);
        assertTrue(salas.consultar(1).getHorarios().isEmpty());
        assertEquals(1, saida.split("Horário inicial antigo", -1).length - 1);
        assertEquals(1, saida.split("Novo horário inicial", -1).length - 1);
    }

    @Test void leitorNaoVeAcoesAdministrativasMasContinuaProtegidoAoDigitaLas() throws Exception {
        String saida = executarSalas(ana, "1\n\n2\n\n0\n");
        assertFalse(saida.contains("1 - Cadastrar sala"), saida);
        assertFalse(saida.contains("4 - Atualizar sala"), saida);
        assertFalse(saida.contains("5 - Excluir sala"), saida);
        assertFalse(saida.contains("6 - Gerenciar equipamentos"), saida);
        assertFalse(saida.contains("7 - Gerenciar horários"), saida);
        assertTrue(saida.contains("Você não tem permissão"), saida);
        assertTrue(saida.contains("Sala 01"), saida);
        assertEquals(3, salas.listar().size());
    }
}
