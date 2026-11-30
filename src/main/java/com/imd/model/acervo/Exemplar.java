package com.imd.model.acervo;

public class Exemplar {

    private String codigo;
    private boolean emprestado;
    private LivroFisico livro;

    public Exemplar(String codigo, LivroFisico livro) {
        this(codigo, livro, false);
    }

    public Exemplar(String codigo, LivroFisico livro, boolean emprestado) {
        if(codigo==null || codigo.isBlank() || livro==null) throw new com.imd.exception.DadosInvalidosException("Código e livro do exemplar são obrigatórios.");
        this.codigo = codigo;
        this.livro = livro;
        this.emprestado = emprestado;
    }

    public String getCodigo() {
        return codigo;
    }

    public boolean getEmprestado() {
        return emprestado;
    }

    public LivroFisico getLivro() {
        return livro;
    }

    public boolean isEmprestado() {
        return emprestado;
    }

    public void emprestar() {
        if (emprestado) throw new com.imd.exception.OperacaoInvalidaException("Exemplar já emprestado.");
        emprestado = true;
    }

    public void devolver() {
        if (!emprestado) throw new com.imd.exception.OperacaoInvalidaException("Exemplar não está emprestado.");
        emprestado = false;
    }
}
