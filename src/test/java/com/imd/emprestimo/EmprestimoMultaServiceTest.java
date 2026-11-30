package com.imd.emprestimo;

import com.imd.enums.StatusMulta;
import com.imd.exception.AcessoNegadoException;
import com.imd.exception.OperacaoInvalidaException;
import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.infraestrutura.banco.InicializadorBanco;
import com.imd.model.usuario.Aluno;
import com.imd.model.usuario.Bibliotecario;
import com.imd.repository.AcervoRepository;
import com.imd.repository.UsuarioRepository;
import com.imd.repository.jdbc.EmprestimoFisicoRepository;
import com.imd.repository.jdbc.MultaRepository;
import com.imd.service.AcervoFisicoService;
import com.imd.service.AcervoService;
import com.imd.service.EmprestimoMultaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EmprestimoMultaServiceTest {

    private FabricaConexoes fabrica;
    private EmprestimoMultaService service;
    private AcervoRepository acervoRepo;
    private UsuarioRepository usuarioRepo;
    private Bibliotecario admin;
    private Aluno aluno;
    private Aluno outroAluno;
    private long livroId;

    @BeforeEach
    void setup() throws Exception {
        fabrica = new FabricaConexoes("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new InicializadorBanco(fabrica).inicializar();

        acervoRepo = new AcervoRepository(fabrica);
        usuarioRepo = new UsuarioRepository(fabrica);

        service = new EmprestimoMultaService(new AcervoService(acervoRepo));

        long adminId = usuarioRepo.salvar(new Bibliotecario(null, "Admin", "admin@teste.com", "hash12345", "BIB001"));
        admin = (Bibliotecario) usuarioRepo.buscarPorId(adminId).get();

        long alunoId = usuarioRepo.salvar(new Aluno(null, "Aluno Teste", "aluno@teste.com", "hash12345", "ALU001", "TI"));
        aluno = (Aluno) usuarioRepo.buscarPorId(alunoId).get();

        long outroId = usuarioRepo.salvar(new Aluno(null, "Outro Aluno", "outro@teste.com", "hash12345", "ALU002", "TI"));
        outroAluno = (Aluno) usuarioRepo.buscarPorId(outroId).get();

        livroId = acervoRepo.cadastrar("Clean Code", "Robert C. Martin", "9780132350884", null, List.of("EX-01", "EX-02"));
    }

    @Test
    void realizarEmprestimoEDevolverSemAtrasoNaoGeraMulta() throws Exception {
        long empId = service.emprestar(admin, aluno.getId(), livroId);

        assertTrue(empId > 0);
        assertEquals(1, acervoFisicoServiceContarLivres());

        service.devolver(admin, empId);
        assertTrue(service.consultar(admin, aluno.getId()).getFirst().getMultas().isEmpty());
        assertEquals(com.imd.enums.StatusEmprestimo.DEVOLVIDO,
                new EmprestimoFisicoRepository(fabrica).buscarPorId(empId).orElseThrow().status());
        assertEquals(2, acervoFisicoServiceContarLivres());
    }

    @Test
    void devolucaoComAtrasoGeraMultaBloqueiaNovoEmprestimoEPermiteQuitacao() throws Exception {
        long empId = service.emprestar(admin, aluno.getId(), livroId);
        // O relógio da aplicação permanece real; somente a previsão deste cenário é vencida.
        acervoRepo.getBanco().transacao(() -> {
            acervoRepo.getBanco().atualizar("UPDATE emprestimos SET data_inicio=?,data_prevista=? WHERE id=?",
                    LocalDate.now().minusDays(aluno.prazoEmprestimo() + 3), LocalDate.now().minusDays(3), empId);
            return null;
        });
        service.devolver(admin, empId);

        var multa = new MultaRepository(fabrica).listarPorLeitor(aluno.getId()).getFirst();
        assertEquals(3, multa.diasAtraso());
        assertEquals(6.00, multa.valor());
        assertEquals(StatusMulta.PENDENTE, multa.status());

        assertThrows(OperacaoInvalidaException.class, () ->
                service.emprestar(admin, aluno.getId(), livroId));

        service.quitarMulta(admin, multa.id());
        var multas = new MultaRepository(fabrica).listarPorLeitor(aluno.getId());
        assertEquals(StatusMulta.PAGA, multas.getFirst().status());

        assertDoesNotThrow(() -> service.emprestar(admin, aluno.getId(), livroId));
    }

    @Test
    void renovarEmprestimoComLeitorInvalidoDeveFalhar() throws Exception {
        LocalDate hoje = LocalDate.now();
        long empId = service.emprestar(admin, aluno.getId(), livroId);

        assertThrows(AcessoNegadoException.class, () -> service.renovar(outroAluno, empId));

        service.renovar(aluno, empId);
        LocalDate novaData = new EmprestimoFisicoRepository(fabrica).buscarPorId(empId).orElseThrow().dataPrevista();
        assertEquals(hoje.plusDays(aluno.prazoEmprestimo() * 2L), novaData);
    }

    @Test
    void alunoSoPodeConsultarPropriosDados() throws Exception {
        assertDoesNotThrow(() -> service.consultar(aluno, aluno.getId()));
        assertThrows(AcessoNegadoException.class, () ->
                service.consultar(aluno, outroAluno.getId()));
    }

    private int acervoFisicoServiceContarLivres() throws Exception {
        return new AcervoFisicoService(acervoRepo).contarExemplaresLivres(livroId);
    }
}
