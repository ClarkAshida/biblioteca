package com.imd.model.sala;

import com.imd.enums.StatusSala;

import java.util.ArrayList;
import java.util.List;

public class SalaEstudo {

    private Long id;
    private String identificacao;
    private int capacidade;
    private int tempoMaximoPermanencia;
    private StatusSala status;
    private final List<Equipamento> equipamentos = new ArrayList<>();
    private final List<HorarioSala> horarios = new ArrayList<>();
    private final List<ReservaSala> reservas = new ArrayList<>();

    public SalaEstudo(Long id, String identificacao, int capacidade, int tempoMaximoPermanencia) {
        this.id = id;
        this.identificacao = identificacao;
        this.capacidade = capacidade;
        this.tempoMaximoPermanencia = tempoMaximoPermanencia;
        this.status = StatusSala.LIVRE;
    }

    public StatusSala consultarStatus() {
        if (status == StatusSala.OCUPADA) return StatusSala.OCUPADA;
        if (status == StatusSala.RESERVADA) return StatusSala.RESERVADA;
        return StatusSala.LIVRE;
    }

    public List<Equipamento> listarEquipamentosDisponiveis() {
        return equipamentos.stream().filter(Equipamento::isDisponivel).toList();
    }

    public void definirStatus(StatusSala status) {
        if (status == null) throw new IllegalArgumentException("Status da sala é obrigatório.");
        this.status = status;
    }

    public void adicionarEquipamento(Equipamento equipamento) {
        if (equipamento != null) equipamentos.add(equipamento);
    }

    public void limparEquipamentos() {
        equipamentos.clear();
    }

    public void adicionarHorario(HorarioSala horario) {
        if (horario != null) horarios.add(horario);
    }

    public void adicionarReserva(ReservaSala reserva) {
        if (reserva != null) reservas.add(reserva);
    }

    public void atualizarDados(String identificacao, int capacidade, int tempoMaximoPermanencia) {
        if (identificacao == null || identificacao.isBlank()) throw new IllegalArgumentException("Identificação é obrigatória.");
        if (capacidade < 1) throw new IllegalArgumentException("Capacidade deve ser positiva.");
        if (tempoMaximoPermanencia < 1) throw new IllegalArgumentException("Tempo máximo deve ser positivo.");
        this.identificacao = identificacao.strip();
        this.capacidade = capacidade;
        this.tempoMaximoPermanencia = tempoMaximoPermanencia;
    }

    public Long getId() {
        return id;
    }

    public String getIdentificacao() {
        return identificacao;
    }

    public int getCapacidade() {
        return capacidade;
    }

    public int getTempoMaximoPermanencia() {
        return tempoMaximoPermanencia;
    }

    public StatusSala getStatus() {
        return status;
    }

    public List<Equipamento> getEquipamentos() {
        return List.copyOf(equipamentos);
    }

    public List<HorarioSala> getHorarios() {
        return List.copyOf(horarios);
    }

    public List<ReservaSala> getReservas() {
        return List.copyOf(reservas);
    }
}
