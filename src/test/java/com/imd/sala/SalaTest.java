package com.imd.sala;

import com.imd.enums.StatusReservaSala;
import com.imd.infraestrutura.banco.*;
import com.imd.repository.SalaRepository;
import com.imd.repository.UsuarioRepository;
import com.imd.service.SalaService;
import com.imd.model.usuario.Aluno;
import org.junit.jupiter.api.*;

import java.time.*;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SalaTest {
    private FabricaConexoes fabrica;
    private SalaService salas;
    private UsuarioRepository usuarios;

    @BeforeEach
    void preparar() throws Exception {
        fabrica = new FabricaConexoes("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new InicializadorBanco(fabrica).inicializar();
        usuarios = new UsuarioRepository(fabrica);
        salas = new SalaService(new SalaRepository(fabrica));
    }

    @Test
    void crudHorariosEquipamentosEReservas() throws Exception {
        long salaId = salas.cadastrar("Sala A", 8, 120);
        salas.cadastrarEquipamento(salaId, "Projetor", true);
        salas.cadastrarHorario(salaId, LocalTime.of(8, 0), LocalTime.of(18, 0));

        var sala = salas.consultar(salaId);
        assertEquals(1, sala.getEquipamentos().size());
        assertEquals(1, sala.getHorarios().size());

        var aluno = new Aluno(null, "Ana", "ana@teste.com", "hash", "2026001", "Sistemas");
        long alunoId = usuarios.salvar(aluno);
        long reservaId = salas.criarReserva(alunoId, salaId, LocalDate.now().plusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0));
        assertTrue(reservaId > 0);
        assertThrows(IllegalArgumentException.class, () ->
                salas.criarReserva(alunoId, salaId, LocalDate.now().plusDays(1), LocalTime.of(9, 30), LocalTime.of(10, 30)));
        assertThrows(IllegalArgumentException.class, () ->
                salas.criarReserva(alunoId, salaId, LocalDate.now().plusDays(1), LocalTime.of(7, 0), LocalTime.of(8, 30)));

        salas.atualizarEquipamento(salaId, "Projetor", false);
        assertFalse(salas.consultar(salaId).getEquipamentos().getFirst().isDisponivel());
        salas.removerEquipamento(salaId, "Projetor");
        assertTrue(salas.consultar(salaId).getEquipamentos().isEmpty());

        salas.cancelarReserva(reservaId, alunoId);
        assertEquals(StatusReservaSala.CANCELADA, salas.consultarReserva(reservaId).getStatus());
        salas.atualizar(salaId, "Sala Atualizada", 10, 90, sala.getStatus());
        assertEquals("Sala Atualizada", salas.consultar(salaId).getIdentificacao());
        salas.excluir(salaId);
        assertThrows(IllegalArgumentException.class, () -> salas.consultar(salaId));
    }

    @Test
    void exclusaoERollbackMantemIntegridade() throws Exception {
        long salaId = salas.cadastrar("Sala B", 4, 60);
        salas.cadastrarHorario(salaId, LocalTime.of(8, 0), LocalTime.of(12, 0));
        var aluno = new Aluno(null, "Bia", "bia@teste.com", "hash", "2026002", "Computação");
        long alunoId = usuarios.salvar(aluno);
        long reservaId = salas.criarReserva(alunoId, salaId, LocalDate.now().plusDays(1), LocalTime.of(8, 0), LocalTime.of(9, 0));

        assertThrows(IllegalArgumentException.class, () -> salas.excluir(salaId));
        assertNotNull(salas.consultar(salaId));
        assertThrows(IllegalArgumentException.class, () -> salas.cadastrarEquipamento(salaId, "", true));
        assertNotNull(salas.consultarReserva(reservaId));
    }

    @Test
    void impedimentoDeDuplicidadeParaMesmoUsuarioESala() throws Exception {
        long salaId = salas.cadastrar("Sala C", 6, 60);
        salas.cadastrarHorario(salaId, LocalTime.of(8, 0), LocalTime.of(18, 0));
        long alunoId = usuarios.salvar(new Aluno(null, "Caio", "caio@teste.com", "hash", "2026003", "TI"));
        LocalDate dia = LocalDate.now().plusDays(2);
        salas.criarReserva(alunoId, salaId, dia, LocalTime.of(10, 0), LocalTime.of(11, 0));

        assertThrows(IllegalArgumentException.class, () ->
                salas.criarReserva(alunoId, salaId, dia, LocalTime.of(10, 30), LocalTime.of(11, 30)));
    }

    @Test void checkInCheckOutEHistoricoDeOcupacao() throws Exception {
        var repo=new SalaRepository(fabrica);
        long sala=salas.cadastrar("Ciclo",4,60);
        salas.cadastrarHorario(sala,LocalTime.of(8,0),LocalTime.of(18,0));
        long aluno=usuarios.salvar(new Aluno(null,"Dani","dani@teste.com","hash","Dani","TI"));
        long reserva=repo.criarReserva(aluno,sala,LocalDate.now(),LocalTime.of(9,0),LocalTime.of(10,0));
        assertThrows(IllegalArgumentException.class,()->salas.checkOut(reserva,aluno,LocalTime.of(9,30)));
        assertThrows(IllegalArgumentException.class,()->salas.checkIn(reserva,aluno+1,LocalTime.of(9,0)));
        salas.checkIn(reserva,aluno,LocalTime.of(9,0));
        assertEquals(com.imd.enums.StatusSala.OCUPADA,salas.consultar(sala).getStatus());
        assertThrows(IllegalArgumentException.class,()->salas.cancelarReserva(reserva,aluno));
        assertThrows(IllegalArgumentException.class,()->salas.checkIn(reserva,aluno,LocalTime.of(9,0)));
        salas.checkOut(reserva,aluno,LocalTime.of(9,30));
        assertEquals(StatusReservaSala.FINALIZADA,salas.consultarReserva(reserva).getStatus());
        assertEquals(com.imd.enums.StatusSala.LIVRE,salas.consultar(sala).getStatus());
        var relatorio=new com.imd.model.relatorio.RelatorioOcupacaoSalas(new Banco(fabrica));
        assertTrue(relatorio.gerar(LocalDate.now(),LocalDate.now()).contains("30 min"));
    }

    @Test void expiracaoLiberaSalaEEncerraUsoNoLimite() throws Exception {
        var repo=new SalaRepository(fabrica);
        long sala=salas.cadastrar("Vencimento",4,60);
        salas.cadastrarHorario(sala,LocalTime.of(8,0),LocalTime.of(18,0));
        long aluno=usuarios.salvar(new Aluno(null,"Eva","eva@teste.com","hash","Eva","TI"));
        long expirada=repo.criarReserva(aluno,sala,LocalDate.now(),LocalTime.of(8,0),LocalTime.of(9,0));
        repo.expirarReservasNaoUtilizadas(LocalDate.now(),LocalTime.of(9,0));
        assertEquals(StatusReservaSala.EXPIRADA,salas.consultarReserva(expirada).getStatus());
        assertEquals(com.imd.enums.StatusSala.LIVRE,salas.consultar(sala).getStatus());
        long emUso=repo.criarReserva(aluno,sala,LocalDate.now(),LocalTime.of(10,0),LocalTime.of(11,0));
        salas.checkIn(emUso,aluno,LocalTime.of(10,0));
        repo.expirarReservasNaoUtilizadas(LocalDate.now(),LocalTime.of(11,0));
        assertEquals(StatusReservaSala.FINALIZADA,salas.consultarReserva(emUso).getStatus());
        assertEquals(LocalTime.of(11,0),salas.consultarReserva(emUso).getHoraCheckOut());
    }

    @Test void cancelarUmaReservaNaoLiberaSalaComOutraReserva() throws Exception {
        long sala=salas.cadastrar("Fila de horários",4,60);
        salas.cadastrarHorario(sala,LocalTime.of(8,0),LocalTime.of(18,0));
        long aluno=usuarios.salvar(new Aluno(null,"Fabi","fabi@teste.com","hash","Fabi","TI"));
        long primeira=salas.criarReserva(aluno,sala,LocalDate.now().plusDays(1),LocalTime.of(8,0),LocalTime.of(9,0));
        salas.criarReserva(aluno,sala,LocalDate.now().plusDays(1),LocalTime.of(10,0),LocalTime.of(11,0));
        salas.cancelarReserva(primeira,aluno);
        assertEquals(com.imd.enums.StatusSala.RESERVADA,salas.consultar(sala).getStatus());
    }
}
