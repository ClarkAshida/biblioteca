package com.imd.emprestimo;

import com.imd.enums.*;
import com.imd.exception.OperacaoInvalidaException;
import com.imd.model.acervo.*;
import com.imd.model.emprestimo.*;
import com.imd.model.usuario.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class ModeloEmprestimoTest {
    @Test void polimorfismoDeMateriaisEEstadosDeEmprestimo() {
        var leitor=new Aluno(1L,"Ana","ana@teste.com","hash","1","TI");
        var livro=new LivroFisico(1L,"Livro","Autor","123");
        livro.adicionarExemplar(new Exemplar("A",livro));
        Material fisico=livro,digital=new EBook(2L,"Digital","Autor","456",1);
        Emprestimo e=fisico.criarEmprestimo(leitor);
        e.restaurar(LocalDate.now().minusDays(3),null,StatusEmprestimo.ATIVO);
        assertEquals(6,e.calcularMulta());e.devolver();
        assertTrue(leitor.possuiMultasPendentes());
        assertThrows(OperacaoInvalidaException.class,()->digital.criarEmprestimo(leitor));
        e.getMultas().getFirst().quitar();
        Emprestimo d=digital.criarEmprestimo(leitor);
        assertFalse(digital.consultarDisponibilidade());assertEquals(0,d.calcularMulta());
        d.devolver();assertTrue(digital.consultarDisponibilidade());
        assertThrows(OperacaoInvalidaException.class,d::devolver);
        assertThrows(OperacaoInvalidaException.class,d::renovar);
    }
}
