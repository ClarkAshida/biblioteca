package com.imd.infraestrutura.banco;

import com.imd.infraestrutura.seguranca.GeradorHash;
import com.imd.model.usuario.Aluno;
import com.imd.repository.*;
import com.imd.service.AutenticacaoService;
import org.junit.jupiter.api.*;
import java.sql.SQLException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CargaInicialTest {
    FabricaConexoes fabrica;
    Banco banco;
    CargaInicial carga;
    @BeforeEach void preparar() throws Exception {
        fabrica = new FabricaConexoes("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new InicializadorBanco(fabrica).inicializar();
        banco = new Banco(fabrica); carga = new CargaInicial(fabrica);
    }
    long contar(String tabela) throws SQLException { return banco.transacao(() -> banco.contar("SELECT COUNT(*) FROM " + tabela)); }

    @Test void carregaExemplosComLoginValido() throws Exception {
        assertTrue(carga.carregar());
        assertEquals(5, contar("usuarios")); assertEquals(8, contar("materiais"));
        assertEquals(10, contar("exemplares")); assertEquals(3, contar("salas_estudo"));
        assertEquals(6, contar("equipamentos")); assertEquals(3, contar("horarios_sala"));
        var login = new AutenticacaoService(new UsuarioRepository(fabrica));
        assertEquals("Flávio", login.login("flavio@gmail.com", "flavio123").getNome());
        assertTrue(login.login("admin@biblioteca.com", "admin123").temPermissao(com.imd.enums.Permissao.GERENCIAR_ACERVO));
        assertEquals(30, ((com.imd.model.usuario.Leitor) login.login("carlos@biblioteca.com", "professor123")).prazoEmprestimo());
        assertTrue(new AcervoRepository(fabrica).listar().stream().allMatch(m -> m.consultarDisponibilidade()));
    }

    @Test void naoDuplicaNemRecriaExemplosExcluidos() throws Exception {
        carga.carregar();
        var usuarios = new UsuarioRepository(fabrica);
        long id = usuarios.buscarPorEmail("ana@biblioteca.com").orElseThrow().getId();
        usuarios.remover(id);
        assertFalse(new CargaInicial(fabrica).carregar());
        assertEquals(4, contar("usuarios")); assertEquals(8, contar("materiais"));
    }

    @Test void preservaContaExistente() throws Exception {
        var usuarios = new UsuarioRepository(fabrica);
        usuarios.salvar(new Aluno(null,"Meu cadastro","flavio@gmail.com",GeradorHash.gerar("outrasenha"),"MINHA","Computação"));
        carga.carregar();
        var flavio = usuarios.buscarPorEmail("flavio@gmail.com").orElseThrow();
        assertEquals("Meu cadastro", flavio.getNome()); assertTrue(flavio.autenticar("outrasenha"));
        assertFalse(flavio.autenticar("flavio123")); assertEquals(5, contar("usuarios"));
    }

    @Test void falhaReverteCargaInteiraEPermiteNovaTentativa() throws Exception {
        banco.transacao(() -> { banco.atualizar("ALTER TABLE materiais ADD CONSTRAINT impedir_seed CHECK(titulo<>'Dom Casmurro')"); return null; });
        assertThrows(SQLException.class, carga::carregar);
        assertEquals(0, contar("usuarios")); assertEquals(0, contar("materiais")); assertEquals(0, contar("cargas_iniciais"));
        banco.transacao(() -> { banco.atualizar("ALTER TABLE materiais DROP CONSTRAINT impedir_seed"); return null; });
        assertTrue(carga.carregar());
    }
}
