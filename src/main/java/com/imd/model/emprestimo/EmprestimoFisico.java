package com.imd.model.emprestimo;

import com.imd.model.acervo.Exemplar;
import com.imd.model.acervo.LivroFisico;
import com.imd.model.usuario.Leitor;

import java.time.LocalDate;

public class EmprestimoFisico extends Emprestimo {

    private Exemplar exemplar;

    public EmprestimoFisico(Long id, Leitor leitor, Exemplar exemplar, LocalDate dataInicio) {
        super(id, leitor, dataInicio);
        this.exemplar = exemplar;
    }

    @Override
    public void devolver() {
        exigirAtivo();
        double valor = calcularMulta();
        exemplar.devolver();
        encerrar(com.imd.enums.StatusEmprestimo.DEVOLVIDO);
        if (valor > 0) adicionarMulta(new Multa(null, valor,
                (int) java.time.temporal.ChronoUnit.DAYS.between(getDataPrevista(), getDataEncerramento())));
    }

    @Override
    public void expirar() {
        exigirAtivo(); // Atraso físico mantém a posse do exemplar até a devolução.
    }

    @Override
    public double calcularMulta() {
        return multaProgressiva(java.time.temporal.ChronoUnit.DAYS.between(getDataPrevista(),
                getDataEncerramento() == null ? LocalDate.now() : getDataEncerramento()));
    }

    public Exemplar getExemplar() {
        return exemplar;
    }

    @Override
    public LivroFisico getMaterial() {
        return exemplar.getLivro();
    }
}
