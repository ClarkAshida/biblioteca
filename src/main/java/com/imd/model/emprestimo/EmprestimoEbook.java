package com.imd.model.emprestimo;

import com.imd.model.acervo.EBook;
import com.imd.model.usuario.Leitor;

import java.time.LocalDate;

public class EmprestimoEbook extends Emprestimo {

    private EBook ebook;

    public EmprestimoEbook(Long id, Leitor leitor, EBook ebook, LocalDate dataInicio) {
        super(id, leitor, dataInicio);
        this.ebook = ebook;
    }

    @Override
    public void devolver() {
        finalizar(com.imd.enums.StatusEmprestimo.DEVOLVIDO);
    }

    @Override
    public void expirar() {
        if (!LocalDate.now().isAfter(getDataPrevista())) throw new com.imd.exception.OperacaoInvalidaException("Acesso ainda está no prazo.");
        finalizar(com.imd.enums.StatusEmprestimo.EXPIRADO);
    }

    public void revogar() {
        finalizar(com.imd.enums.StatusEmprestimo.REVOGADO);
    }

    @Override
    public double calcularMulta() {
        return 0;
    }

    private void finalizar(com.imd.enums.StatusEmprestimo status) {
        exigirAtivo();
        ebook.liberarLicenca();
        encerrar(status);
    }

    public EBook getEbook() {
        return ebook;
    }

    @Override
    public EBook getMaterial() {
        return ebook;
    }
}
