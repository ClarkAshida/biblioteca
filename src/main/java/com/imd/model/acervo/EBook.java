package com.imd.model.acervo;

import com.imd.model.emprestimo.EmprestimoEbook;
import com.imd.model.usuario.Leitor;

public class EBook extends Material {

    private int licencasTotais;
    private int licencasEmUso;

    public EBook(Long id, String titulo, String autor, String isbn, int licencasTotais) {
        this(id, titulo, autor, isbn, licencasTotais, 0);
    }

    public EBook(Long id, String titulo, String autor, String isbn, int licencasTotais, int licencasEmUso) {
        super(id, titulo, autor, isbn);
        if (licencasTotais < 1 || licencasEmUso < 0 || licencasEmUso > licencasTotais)
            throw new com.imd.exception.OperacaoInvalidaException("Quantidade de licenças inválida.");
        this.licencasTotais = licencasTotais;
        this.licencasEmUso = licencasEmUso;
    }

    @Override
    public boolean consultarDisponibilidade() {
        return licencasEmUso < licencasTotais;
    }

    @Override
    public EmprestimoEbook criarEmprestimo(Leitor leitor) {
        leitor.validarNovoEmprestimo();
        ocuparLicenca();
        var emprestimo = new EmprestimoEbook(null, leitor, this, java.time.LocalDate.now());
        leitor.adicionarEmprestimo(emprestimo);
        return emprestimo;
    }

    public void revogarAcesso(EmprestimoEbook emprestimo) {
        if (emprestimo == null || emprestimo.getEbook() != this)
            throw new com.imd.exception.OperacaoInvalidaException("Empréstimo não pertence a este e-book.");
        emprestimo.revogar();
    }

    public void ocuparLicenca() {
        if (!consultarDisponibilidade()) throw new com.imd.exception.OperacaoInvalidaException("Não há licença disponível.");
        licencasEmUso++;
    }

    public void liberarLicenca() {
        if (licencasEmUso == 0) throw new com.imd.exception.OperacaoInvalidaException("Nenhuma licença em uso.");
        licencasEmUso--;
    }

    public int getLicencasTotais() {
        return licencasTotais;
    }

    public int getLicencasEmUso() {
        return licencasEmUso;
    }
}
