package com.imd.model.sala;

import com.imd.enums.StatusReservaSala;
import com.imd.model.usuario.Leitor;

import java.time.LocalDate;
import java.time.LocalTime;

public class ReservaSala {

    private Long id;
    private LocalDate data;
    private LocalTime horaCheckIn;
    private LocalTime horaCheckOut;
    private StatusReservaSala status;
    private Leitor leitor;
    private SalaEstudo sala;
    private HorarioSala horario;

    public ReservaSala(Long id, Leitor leitor, SalaEstudo sala, LocalDate data, HorarioSala horario) {
        this.id = id;
        this.leitor = leitor;
        this.sala = sala;
        this.data = data;
        this.horario = horario;
        this.status = StatusReservaSala.RESERVADA;
    }

    public void realizarCheckIn() {
        if (status != StatusReservaSala.RESERVADA) throw new IllegalArgumentException("Reserva não está disponível para check-in.");
        LocalTime agora = LocalTime.now();
        if (LocalDate.now().isBefore(data) || LocalDate.now().isAfter(data)) throw new IllegalArgumentException("Check-in permitido somente na data da reserva.");
        var instante=data.atTime(agora);
        var inicio=data.atTime(horario.getInicio());
        if (instante.isBefore(inicio.minusMinutes(15)) || instante.isAfter(inicio.plusMinutes(15)) || !agora.isBefore(horario.getFim()))
            throw new IllegalArgumentException("Fora da janela de check-in.");
        horaCheckIn = agora;
        status = StatusReservaSala.EM_USO;
        sala.definirStatus(com.imd.enums.StatusSala.OCUPADA);
    }

    public void realizarCheckOut() {
        if (status != StatusReservaSala.EM_USO || horaCheckIn == null)
            throw new IllegalArgumentException("É necessário realizar check-in antes do check-out.");
        horaCheckOut = LocalTime.now();
        if (horaCheckOut.isBefore(horaCheckIn)) throw new IllegalArgumentException("Horário de saída inválido.");
        status = StatusReservaSala.FINALIZADA;
        sala.definirStatus(com.imd.enums.StatusSala.LIVRE);
    }

    public void cancelar() {
        if (status != StatusReservaSala.RESERVADA)
            throw new IllegalArgumentException("Somente reservas ainda não iniciadas podem ser canceladas.");
        status = StatusReservaSala.CANCELADA;
        if (sala.consultarStatus() == com.imd.enums.StatusSala.RESERVADA)
            sala.definirStatus(com.imd.enums.StatusSala.LIVRE);
    }

    public void expirar() {
        if (status != StatusReservaSala.RESERVADA)
            throw new IllegalArgumentException("Somente reservas não utilizadas podem expirar.");
        status = StatusReservaSala.EXPIRADA;
        sala.definirStatus(com.imd.enums.StatusSala.LIVRE);
    }

    public void definirStatus(StatusReservaSala status) {
        if (status == null) throw new IllegalArgumentException("Status da reserva é obrigatório.");
        this.status = status;
    }

    public void definirHorarios(LocalTime horaCheckIn, LocalTime horaCheckOut) {
        this.horaCheckIn = horaCheckIn;
        this.horaCheckOut = horaCheckOut;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getData() {
        return data;
    }

    public LocalTime getHoraCheckIn() {
        return horaCheckIn;
    }

    public LocalTime getHoraCheckOut() {
        return horaCheckOut;
    }

    public StatusReservaSala getStatus() {
        return status;
    }

    public Leitor getLeitor() {
        return leitor;
    }

    public SalaEstudo getSala() {
        return sala;
    }

    public HorarioSala getHorario() {
        return horario;
    }
}
