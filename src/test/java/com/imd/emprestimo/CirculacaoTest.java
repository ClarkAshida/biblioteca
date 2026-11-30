package com.imd.emprestimo;

import com.imd.enums.*;
import com.imd.exception.*;
import com.imd.infraestrutura.banco.*;
import com.imd.model.acervo.*;
import com.imd.model.emprestimo.*;
import com.imd.model.relatorio.*;
import com.imd.model.usuario.*;
import com.imd.repository.*;
import com.imd.service.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class CirculacaoTest {
    FabricaConexoes fabrica;
    Banco banco;
    AcervoService acervo;
    EmprestimoMultaService service;
    UsuarioRepository usuarios;
    Leitor ana,bia,caio;
    Bibliotecario admin;
    @BeforeEach void preparar() throws Exception {
        iniciar("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1");
        ana=aluno("Ana");bia=aluno("Bia");caio=aluno("Caio");
        long id=usuarios.salvar(new Bibliotecario(null,"Admin","admin@teste.com","hash","admin"));
        admin=(Bibliotecario)usuarios.buscarPorId(id).orElseThrow();
    }
    void iniciar(String url) throws Exception {
        fabrica=new FabricaConexoes(url,"sa","");new InicializadorBanco(fabrica).inicializar();
        banco=new Banco(fabrica);usuarios=new UsuarioRepository(fabrica);
        acervo=new AcervoService(new AcervoRepository(banco));service=new EmprestimoMultaService(acervo);
    }
    Leitor aluno(String nome) throws Exception {
        long id=usuarios.salvar(new Aluno(null,nome,nome+"@teste.com","hash",nome,"TI"));
        return (Leitor)usuarios.buscarPorId(id).orElseThrow();
    }
    long livro(String codigo) throws Exception { return acervo.cadastrarLivro("Livro "+codigo,"Autor",codigo,List.of(codigo)); }
    long ebook(int licencas) throws Exception { return acervo.cadastrarEbook("Digital","Autor","456",licencas); }
    void sql(String sql,Object... args) throws SQLException { banco.transacao(()->{banco.atualizar(sql,args);return null;}); }
    long contar(String sql,Object... args) throws SQLException { return banco.transacao(()->banco.contar(sql,args)); }

    @Test void emprestaDevolveReservaERenovaRespeitandoFila() throws Exception {
        long material=livro("A"),id=service.emprestar(ana,ana.getId(),material);
        assertFalse(acervo.buscar(material).consultarDisponibilidade());
        assertThrows(OperacaoInvalidaException.class,()->service.emprestar(bia,bia.getId(),material));
        var reserva=service.reservar(bia,material);
        assertThrows(OperacaoInvalidaException.class,()->service.renovar(ana,id));
        assertThrows(AcessoNegadoException.class,()->service.devolver(ana,id));
        service.devolver(admin,id);
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(bia).getFirst().getStatus());
        assertFalse(acervo.disponivelPara(material,caio.getId()));
        assertTrue(acervo.disponivelPara(material,bia.getId()));
        assertThrows(OperacaoInvalidaException.class,()->service.emprestar(caio,caio.getId(),material));
        long novo=service.emprestar(bia,bia.getId(),material);
        assertEquals(StatusReservaMaterial.CONCLUIDA,service.consultarReservas(bia).getFirst().getStatus());
        assertTrue(novo>id);assertTrue(reserva.getId()>0);
        assertThrows(OperacaoInvalidaException.class,()->service.devolver(admin,id));
        assertThrows(OperacaoInvalidaException.class,()->service.renovar(ana,id));
    }
    @Test void multaProgressivaBloqueiaNovoEmprestimoAteQuitacao() throws Exception {
        long material=livro("A"),id=service.emprestar(ana,ana.getId(),material);
        sql("UPDATE emprestimos SET data_inicio=?,data_prevista=? WHERE id=?",LocalDate.now().minusDays(18),LocalDate.now().minusDays(3),id);
        service.devolver(admin,id);
        var e=service.consultar(ana,ana.getId()).getFirst();
        assertEquals(6,e.getMultas().getFirst().getValor());
        assertThrows(OperacaoInvalidaException.class,()->service.emprestar(ana,ana.getId(),material));
        long multa=e.getMultas().getFirst().getId();
        assertThrows(AcessoNegadoException.class,()->service.quitarMulta(ana,multa));
        service.quitarMulta(admin,multa);
        assertThrows(OperacaoInvalidaException.class,()->service.quitarMulta(admin,multa));
        assertTrue(service.emprestar(ana,ana.getId(),material)>id);
    }
    @Test void prazoELimitePolimorficosContamFisicosEDigitais() throws Exception {
        long digital=ebook(10);
        service.emprestar(ana,ana.getId(),livro("A"));service.emprestar(ana,ana.getId(),digital);service.emprestar(ana,ana.getId(),digital);
        assertThrows(OperacaoInvalidaException.class,()->service.emprestar(ana,ana.getId(),digital));
        assertEquals(LocalDate.now().plusDays(15),service.consultar(ana,ana.getId()).getFirst().getDataPrevista());
        long pid=usuarios.salvar(new Professor(null,"Prof","prof@teste.com","hash","prof","IMD"));
        var professor=(Leitor)usuarios.buscarPorId(pid).orElseThrow();
        for(int i=0;i<5;i++)service.emprestar(professor,pid,digital);
        assertThrows(OperacaoInvalidaException.class,()->service.emprestar(professor,pid,digital));
        assertEquals(LocalDate.now().plusDays(30),service.consultar(professor,pid).getFirst().getDataPrevista());
    }
    @Test void licencasExpiramUmaUnicaVezSemMultaELiberamFila() throws Exception {
        long digital=ebook(2);
        service.emprestar(ana,ana.getId(),digital);service.emprestar(bia,bia.getId(),digital);
        service.reservar(caio,digital);
        sql("UPDATE emprestimos SET data_prevista=? WHERE material_id=?",LocalDate.now().minusDays(1),digital);
        service.processarPendencias();service.processarPendencias();
        assertEquals(0,((EBook)acervo.buscar(digital)).getLicencasEmUso());
        assertEquals(2,contar("SELECT COUNT(*) FROM emprestimos WHERE status='EXPIRADO'"));
        assertEquals(0,contar("SELECT COUNT(*) FROM multas"));
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(caio).getFirst().getStatus());
        assertThrows(OperacaoInvalidaException.class,()->service.revogar(admin,service.consultar(ana,ana.getId()).getFirst().getId()));
    }
    @Test void revogacaoEEncerramentoDigitalLiberamLicencas() throws Exception {
        long digital=ebook(1),id=service.emprestar(ana,ana.getId(),digital);
        assertThrows(AcessoNegadoException.class,()->service.revogar(ana,id));
        assertThrows(AcessoNegadoException.class,()->service.encerrarDigital(bia,id));
        service.revogar(admin,id);
        assertEquals(StatusEmprestimo.REVOGADO,service.consultar(ana,ana.getId()).getFirst().getStatus());
        long outro=service.emprestar(bia,bia.getId(),digital);service.encerrarDigital(bia,outro);
        assertEquals(0,((EBook)acervo.buscar(digital)).getLicencasEmUso());
    }
    @Test void adicaoDeUnidadesPromoveFilaEImpedeRemocaoDeUnidadeReservada() throws Exception {
        long material=livro("A");service.emprestar(ana,ana.getId(),material);
        service.reservar(bia,material);service.reservar(caio,material);
        acervo.adicionarExemplar(material,"B");
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(bia).getFirst().getStatus());
        assertEquals(StatusReservaMaterial.AGUARDANDO,service.consultarReservas(caio).getFirst().getStatus());
        assertThrows(IllegalArgumentException.class,()->acervo.excluirExemplar("B"));
        long digital=ebook(1);service.emprestar(bia,bia.getId(),digital);service.reservar(ana,digital);
        acervo.editar(digital,"Digital","Autor","456",2);
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(ana).getFirst().getStatus());
        assertThrows(IllegalArgumentException.class,()->acervo.editar(digital,"Digital","Autor","456",1));
    }
    @Test void cancelamentoEExpiracaoPassamOportunidadeAoProximo() throws Exception {
        long material=livro("A"),id=service.emprestar(ana,ana.getId(),material);
        var primeira=service.reservar(bia,material);service.reservar(caio,material);service.devolver(admin,id);
        assertThrows(ReservaInvalidaException.class,()->service.cancelarReserva(ana,primeira.getId()));
        sql("UPDATE reservas_material SET prazo_retirada=? WHERE id=?",java.sql.Timestamp.from(Instant.now().minusSeconds(1)),primeira.getId());
        service.processarPendencias();
        assertEquals(StatusReservaMaterial.EXPIRADA,service.consultarReservas(bia).getFirst().getStatus());
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(caio).getFirst().getStatus());
        service.cancelarReserva(caio,service.consultarReservas(caio).getFirst().getId());
        assertTrue(acervo.disponivelPara(material,ana.getId()));
    }
    @Test void reservaRecusaDuplicidadeMaterialLivreEProprioEmprestimo() throws Exception {
        long material=livro("A");
        assertThrows(ReservaInvalidaException.class,()->service.reservar(bia,material));
        service.emprestar(ana,ana.getId(),material);
        assertThrows(OperacaoInvalidaException.class,()->service.reservar(ana,material));
        service.reservar(bia,material);
        assertThrows(ReservaInvalidaException.class,()->service.reservar(bia,material));
    }
    @Test void falhaNaConclusaoDeReservaReverteEmprestimoEOcupacao() throws Exception {
        long material=livro("A"),id=service.emprestar(ana,ana.getId(),material);
        service.reservar(bia,material);service.devolver(admin,id);
        sql("ALTER TABLE reservas_material ADD CONSTRAINT simular_falha CHECK(status<>'CONCLUIDA')");
        assertThrows(FalhaPersistenciaException.class,()->service.emprestar(bia,bia.getId(),material));
        assertEquals(0,contar("SELECT COUNT(*) FROM emprestimos WHERE leitor_id=?",bia.getId()));
        assertTrue(acervo.buscar(material).consultarDisponibilidade());
        assertEquals(StatusReservaMaterial.DISPONIVEL,service.consultarReservas(bia).getFirst().getStatus());
    }
    @Test void exclusaoPreservaHistoricoEReverteExemplares() throws Exception {
        long material=livro("A");acervo.adicionarExemplar(material,"B");
        long id=service.emprestar(ana,ana.getId(),material);service.devolver(admin,id);
        assertThrows(SQLException.class,()->acervo.excluir(material));
        assertEquals(2,((LivroFisico)acervo.buscar(material)).getExemplares().size());
    }
    @Test void doisClientesDisputamUltimaUnidadeSemEmprestimoDuplicado() throws Exception {
        long material=livro("A");
        var outro=new EmprestimoMultaService(new AcervoService(new AcervoRepository(fabrica)));
        var partida=new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(2)) {
            var a=executor.submit(()->tentar(partida,service,ana,material));
            var b=executor.submit(()->tentar(partida,outro,bia,material));
            partida.countDown();assertEquals(1,a.get(10,TimeUnit.SECONDS)+b.get(10,TimeUnit.SECONDS));
        }
        assertEquals(1,contar("SELECT COUNT(*) FROM emprestimos WHERE status='ATIVO'"));
    }
    int tentar(CountDownLatch partida,EmprestimoMultaService s,Leitor l,long m) throws Exception {
        partida.await();try{s.emprestar(l,l.getId(),m);return 1;}catch(OperacaoInvalidaException e){return 0;}
    }
    @Test void dadosEFilaSobrevivemReabertura(@TempDir Path diretorio) throws Exception {
        String url="jdbc:h2:file:"+diretorio.resolve("biblioteca").toString().replace('\\','/');
        iniciar(url);Leitor l=aluno("Persistente"),outro=aluno("Espera");long material=livro("P");
        service.emprestar(l,l.getId(),material);long reserva=service.reservar(outro,material).getId();
        iniciar(url);
        assertEquals(1,service.consultar(l,l.getId()).size());
        assertEquals(reserva,service.consultarReservas(outro).getFirst().getId());
        assertFalse(acervo.buscar(material).consultarDisponibilidade());
    }
    @Test void relatoriosConsultamDadosPersistidosPorPeriodo() throws Exception {
        long material=livro("A"),id=service.emprestar(ana,ana.getId(),material);
        sql("UPDATE emprestimos SET data_prevista=? WHERE id=?",LocalDate.now().minusDays(2),id);service.devolver(admin,id);
        long digital=ebook(1);service.emprestar(bia,bia.getId(),digital);
        String atrasos=new RelatorioAtrasosMultas(fabrica).gerar(LocalDate.now(),LocalDate.now());
        assertTrue(atrasos.contains("3,00"));
        assertTrue(new RelatorioUtilizacaoEbooks(banco).gerar(LocalDate.now(),LocalDate.now()).contains("Digital"));
        assertTrue(new RelatorioOcupacaoSalas(banco).gerar(LocalDate.now(),LocalDate.now()).contains("Nenhuma reserva"));
        assertThrows(IllegalArgumentException.class,()->new RelatorioUtilizacaoEbooks(banco).gerar(LocalDate.now(),LocalDate.now().minusDays(1)));
    }
    @Test void leitorNaoConsultaNemRenovaEmprestimoDeOutro() throws Exception {
        long id=service.emprestar(ana,ana.getId(),livro("A"));
        assertThrows(AcessoNegadoException.class,()->service.consultar(bia,ana.getId()));
        assertThrows(AcessoNegadoException.class,()->service.renovar(bia,id));
        assertThrows(AcessoNegadoException.class,()->service.emprestar(bia,ana.getId(),ebook(1)));
    }
}
