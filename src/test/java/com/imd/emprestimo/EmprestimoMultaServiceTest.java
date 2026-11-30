package com.imd.emprestimo;

import com.imd.enums.StatusMulta;
import com.imd.exception.AcessoNegadoException;
import com.imd.exception.DadosInvalidosException;
import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.infraestrutura.banco.InicializadorBanco;
import com.imd.model.usuario.Aluno;
import com.imd.model.usuario.Bibliotecario;
import com.imd.repository.AcervoRepository;
import com.imd.repository.UsuarioRepository;
import com.imd.repository.jdbc.EmprestimoFisicoRepository;
import com.imd.repository.jdbc.MultaRepository;
import com.imd.service.AcervoFisicoService;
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

        EmprestimoFisicoRepository empRepo = new EmprestimoFisicoRepository(fabrica);
        MultaRepository multaRepo = new MultaRepository(fabrica);
        AcervoFisicoService acervoFisicoService = new AcervoFisicoService(acervoRepo);

        service = new EmprestimoMultaService(empRepo, multaRepo, acervoFisicoService, null);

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
        LocalDate hoje = LocalDate.now();
        long empId = service.realizarEmprestimoFisico(admin, aluno, livroId, hoje);

        assertTrue(empId > 0);
        assertEquals(1, acervoFisicoServiceContarLivres());

        var multaOpt = service.registrarDevolucao(admin, empId, hoje.plusDays(aluno.prazoEmprestimo()));
        assertTrue(multaOpt.isEmpty());
        assertEquals(2, acervoFisicoServiceContarLivres());
    }

    @Test
    void devolucaoComAtrasoGeraMultaBloqueiaNovoEmprestimoEPermiteQuitacao() throws Exception {
        LocalDate hoje = LocalDate.now();
        long empId = service.realizarEmprestimoFisico(admin, aluno, livroId, hoje);

        LocalDate devolucaoAtrasada = hoje.plusDays(aluno.prazoEmprestimo() + 4);
        var multaOpt = service.registrarDevolucao(admin, empId, devolucaoAtrasada);

        assertTrue(multaOpt.isPresent());
        var multa = multaOpt.get();
        assertEquals(4, multa.diasAtraso());
        assertEquals(10.00, multa.valor());
        assertEquals(StatusMulta.PENDENTE, multa.status());

        assertThrows(DadosInvalidosException.class, () ->
                service.realizarEmprestimoFisico(admin, aluno, livroId, hoje));

        service.quitarMulta(admin, multa.id());
        var multas = service.consultarMultasLeitor(admin, aluno.getId());
        assertEquals(StatusMulta.PAGA, multas.getFirst().status());

        assertDoesNotThrow(() -> service.realizarEmprestimoFisico(admin, aluno, livroId, hoje));
    }

    @Test
    void renovarEmprestimoComLeitorInvalidoDeveFalhar() throws Exception {
        LocalDate hoje = LocalDate.now();
        long empId = service.realizarEmprestimoFisico(admin, aluno, livroId, hoje);

        assertThrows(DadosInvalidosException.class, () ->
                service.renovarEmprestimo(admin, empId, outroAluno.getId(), 5));

        LocalDate novaData = service.renovarEmprestimo(admin, empId, aluno.getId(), 5);
        assertEquals(hoje.plusDays(aluno.prazoEmprestimo() + 5), novaData);
    }

    @Test
    void alunoSoPodeConsultarPropriosDados() throws Exception {
        assertDoesNotThrow(() -> service.consultarEmprestimosLeitor(aluno, aluno.getId()));
        assertThrows(AcessoNegadoException.class, () ->
                service.consultarEmprestimosLeitor(aluno, outroAluno.getId()));
    }

    private int acervoFisicoServiceContarLivres() throws Exception {
        return new AcervoFisicoService(acervoRepo).contarExemplaresLivres(livroId);
    }
}