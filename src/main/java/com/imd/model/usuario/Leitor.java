package com.imd.model.usuario;

import com.imd.enums.Perfil;
import com.imd.exception.DadosInvalidosException;
import com.imd.model.emprestimo.Emprestimo;
import com.imd.model.reserva.ReservaMaterial;
import com.imd.model.sala.ReservaSala;

import java.util.ArrayList;
import java.util.List;

public abstract class Leitor extends Usuario {

    private String matricula;
    private final List<Emprestimo> emprestimos = new ArrayList<>();
    private final List<ReservaMaterial> reservasMaterial = new ArrayList<>();
    private final List<ReservaSala> reservasSala = new ArrayList<>();

    protected Leitor(Long id, String nome, String email, String senhaHash, String matricula) {
        super(id, nome, email, senhaHash, Perfil.LEITOR);
        if (matricula == null || matricula.isBlank()) {
            throw new DadosInvalidosException("A matrícula é obrigatória.");
        }
        this.matricula = matricula;
    }

    public abstract int limiteEmprestimos();

    public abstract int prazoEmprestimo();

    public boolean possuiMultasPendentes() {
        return emprestimos.stream().flatMap(e -> e.getMultas().stream())
                .anyMatch(m -> m.getStatus() == com.imd.enums.StatusMulta.PENDENTE);
    }

    public void adicionarEmprestimo(Emprestimo emprestimo) {
        if (emprestimo.getLeitor() != this) throw new IllegalArgumentException("Empréstimo de outro leitor.");
        if (!emprestimos.contains(emprestimo)) emprestimos.add(emprestimo);
    }

    public void validarNovoEmprestimo() {
        if (possuiMultasPendentes()) throw new com.imd.exception.OperacaoInvalidaException("Leitor possui multa pendente.");
        long ativos = emprestimos.stream().filter(e -> e.getStatus() == com.imd.enums.StatusEmprestimo.ATIVO).count();
        if (ativos >= limiteEmprestimos()) throw new com.imd.exception.OperacaoInvalidaException("Limite de empréstimos atingido.");
    }

    public String getMatricula() {
        return matricula;
    }

    public List<Emprestimo> getEmprestimos() {
        return List.copyOf(emprestimos);
    }

    public List<ReservaMaterial> getReservasMaterial() {
        return List.copyOf(reservasMaterial);
    }

    public List<ReservaSala> getReservasSala() {
        return List.copyOf(reservasSala);
    }
}
