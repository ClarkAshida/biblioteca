package com.imd.service;

import com.imd.enums.StatusSala;
import com.imd.model.sala.*;
import com.imd.repository.SalaRepository;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class SalaService {
    private final SalaRepository repository;

    public SalaService(SalaRepository repository) {
        this.repository = repository;
    }

    private String texto(String valor, int limite) {
        if (valor == null || valor.isBlank() || valor.strip().length() > limite)
            throw new IllegalArgumentException("Campo obrigatório; tamanho máximo: " + limite + ".");
        return valor.strip();
    }

    public long cadastrar(String identificacao, int capacidade, int tempoMaximo) throws SQLException {
        if (capacidade < 1) throw new IllegalArgumentException("Capacidade deve ser positiva.");
        if (tempoMaximo < 1) throw new IllegalArgumentException("Tempo máximo deve ser positivo.");
        return repository.cadastrar(new SalaEstudo(null, texto(identificacao, 100), capacidade, tempoMaximo));
    }

    public List<SalaEstudo> listar() throws SQLException { return repository.listar(); }
    public SalaEstudo consultar(long id) throws SQLException { return repository.buscarPorId(id).orElseThrow(() -> new IllegalArgumentException("Sala não encontrada.")); }

    public void atualizar(long id, String identificacao, int capacidade, int tempoMaximo, StatusSala status) throws SQLException {
        if (status == null) throw new IllegalArgumentException("Status é obrigatório.");
        if (capacidade < 1 || tempoMaximo < 1) throw new IllegalArgumentException("Capacidade e permanência devem ser positivas.");
        repository.atualizar(id, texto(identificacao, 100), capacidade, tempoMaximo, status);
    }

    public void excluir(long id) throws SQLException { repository.excluir(id); }

    public void cadastrarEquipamento(long salaId, String nome, boolean disponivel) throws SQLException {
        consultar(salaId);
        repository.cadastrarEquipamento(salaId, texto(nome, 100), disponivel);
    }

    public void atualizarEquipamento(long salaId, String nome, boolean disponivel) throws SQLException {
        repository.atualizarEquipamento(salaId, texto(nome, 100), disponivel);
    }

    public void removerEquipamento(long salaId, String nome) throws SQLException {
        repository.removerEquipamento(salaId, texto(nome, 100));
    }

    public void cadastrarHorario(long salaId, LocalTime inicio, LocalTime fim) throws SQLException {
        validarHorario(salaId, inicio, fim);
        repository.cadastrarHorario(salaId, inicio, fim);
    }

    public void atualizarHorario(long salaId, LocalTime inicioAntigo, LocalTime fimAntigo, LocalTime inicioNovo, LocalTime fimNovo) throws SQLException {
        validarHorario(salaId, inicioNovo, fimNovo);
        repository.atualizarHorario(salaId, inicioAntigo, fimAntigo, inicioNovo, fimNovo);
    }

    public void removerHorario(long salaId, LocalTime inicio, LocalTime fim) throws SQLException {
        repository.removerHorario(salaId, inicio, fim);
    }

    private void validarHorario(long salaId, LocalTime inicio, LocalTime fim) throws SQLException {
        consultar(salaId);
        if (inicio == null || fim == null || !inicio.isBefore(fim)) throw new IllegalArgumentException("Intervalo de horário inválido.");
        if (java.time.Duration.between(inicio, fim).toMinutes() < 1) throw new IllegalArgumentException("Intervalo de horário muito curto.");
    }

    public long criarReserva(long leitorId, long salaId, LocalDate data, LocalTime inicio, LocalTime fim) throws SQLException {
        if (leitorId < 1) throw new IllegalArgumentException("Usuário inválido.");
        if (data == null || data.isBefore(LocalDate.now())) throw new IllegalArgumentException("A data da reserva não pode ser anterior a hoje.");
        if (inicio == null || fim == null || !inicio.isBefore(fim)) throw new IllegalArgumentException("Intervalo de horário inválido.");
        var sala = consultar(salaId);
        if (data.equals(LocalDate.now()) && !inicio.isAfter(LocalTime.now())) throw new IllegalArgumentException("O horário de início deve estar no futuro.");
        long duracao = java.time.Duration.between(inicio, fim).toMinutes();
        if (duracao > sala.getTempoMaximoPermanencia()) throw new IllegalArgumentException("Reserva excede o tempo máximo de permanência da sala.");
        return repository.criarReserva(leitorId, salaId, data, inicio, fim);
    }

    public List<ReservaSala> listarReservas() throws SQLException { return repository.listarReservas(); }
    public ReservaSala consultarReserva(long id) throws SQLException { return repository.buscarReservaPorId(id).orElseThrow(() -> new IllegalArgumentException("Reserva não encontrada.")); }
    public List<ReservaSala> listarReservasPorUsuario(long usuarioId) throws SQLException { return repository.listarReservasPorUsuario(usuarioId); }
    public List<ReservaSala> listarReservasPorSala(long salaId) throws SQLException { return repository.listarReservasPorSala(salaId); }
    public List<ReservaSala> listarReservasPorPeriodo(LocalDate inicio, LocalDate fim) throws SQLException {
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw new IllegalArgumentException("Período inválido.");
        return repository.listarReservasPorPeriodo(inicio, fim);
    }

    public boolean verificarDisponibilidade(long salaId, LocalDate data, LocalTime inicio, LocalTime fim) throws SQLException {
        if (data == null || data.isBefore(LocalDate.now())) return false;
        if (inicio == null || fim == null || !inicio.isBefore(fim)) return false;
        var sala = consultar(salaId);
        if (data.equals(LocalDate.now()) && !inicio.isAfter(LocalTime.now())) return false;
        if (java.time.Duration.between(inicio,fim).toMinutes()>sala.getTempoMaximoPermanencia()) return false;
        boolean horarioExiste = sala.getHorarios().stream().anyMatch(h -> !inicio.isBefore(h.getInicio()) && !fim.isAfter(h.getFim()));
        if (!horarioExiste) return false;
        return listarReservasPorSala(salaId).stream().noneMatch(r -> r.getData().equals(data)
                && (r.getStatus()==com.imd.enums.StatusReservaSala.RESERVADA || r.getStatus()==com.imd.enums.StatusReservaSala.EM_USO)
                && inicio.isBefore(r.getHorario().getFim()) && fim.isAfter(r.getHorario().getInicio()));
    }

    public void checkIn(long reservaId, long leitorId, LocalTime hora) throws SQLException {
        if (hora == null) hora = LocalTime.now();
        repository.realizarCheckIn(reservaId, leitorId, hora);
    }

    public void checkOut(long reservaId, long leitorId, LocalTime hora) throws SQLException {
        if (hora == null) hora = LocalTime.now();
        repository.realizarCheckOut(reservaId, leitorId, hora);
    }

    public void cancelarReserva(long reservaId, long leitorId) throws SQLException { repository.cancelarReserva(reservaId, leitorId); }

    public void expirarReservasNaoUtilizadas() throws SQLException {
        repository.expirarReservasNaoUtilizadas(LocalDate.now(), LocalTime.now());
    }
}
