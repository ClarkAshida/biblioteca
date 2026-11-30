package com.imd.repository;

import com.imd.enums.StatusReservaSala;
import com.imd.enums.StatusSala;
import com.imd.infraestrutura.banco.FabricaConexoes;
import com.imd.model.sala.*;
import com.imd.model.usuario.Leitor;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public final class SalaRepository {
    private final FabricaConexoes fabrica;
    private final UsuarioRepository usuarios;

    public SalaRepository(FabricaConexoes fabrica) {
        this.fabrica = fabrica;
        this.usuarios = new UsuarioRepository(fabrica);
    }

    public long cadastrar(SalaEstudo sala) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement(
                "INSERT INTO salas_estudo(identificacao,capacidade,tempo_maximo_permanencia,status) VALUES (?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            s.setString(1, sala.getIdentificacao());
            s.setInt(2, sala.getCapacidade());
            s.setInt(3, sala.getTempoMaximoPermanencia());
            s.setString(4, sala.getStatus().name());
            s.executeUpdate();
            try (var k = s.getGeneratedKeys()) {
                if (!k.next()) throw new SQLException("Não foi possível obter o ID da sala.");
                return k.getLong(1);
            }
        }
    }

    public List<SalaEstudo> listar() throws SQLException {
        List<SalaEstudo> salas = new ArrayList<>();
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM salas_estudo ORDER BY id");
             var r = s.executeQuery()) {
            while (r.next()) salas.add(mapearSala(c, r));
        }
        return salas;
    }

    public java.util.Optional<SalaEstudo> buscarPorId(long id) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM salas_estudo WHERE id=?")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                return r.next() ? java.util.Optional.of(mapearSala(c, r)) : java.util.Optional.empty();
            }
        }
    }

    public void atualizar(long id, String identificacao, int capacidade, int tempoMaximo, StatusSala status) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement(
                "UPDATE salas_estudo SET identificacao=?,capacidade=?,tempo_maximo_permanencia=?,status=? WHERE id=?")) {
            s.setString(1, identificacao); s.setInt(2, capacidade); s.setInt(3, tempoMaximo);
            s.setString(4, status.name()); s.setLong(5, id);
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Sala não encontrada.");
        }
    }

    public void excluir(long id) throws SQLException {
        try (var c = fabrica.abrirConexao()) {
            c.setAutoCommit(false); bloquearOperacoes(c);
            try {
                try (var s = c.prepareStatement("SELECT 1 FROM salas_estudo WHERE id=? FOR UPDATE")) {
                    s.setLong(1, id);
                    try (var r = s.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Sala não encontrada."); }
                }
                try (var s = c.prepareStatement("SELECT 1 FROM reservas_sala WHERE sala_id=? AND status IN ('RESERVADA','EM_USO')")) {
                    s.setLong(1, id);
                    try (var r = s.executeQuery()) { if (r.next()) throw new IllegalArgumentException("Sala possui reservas ativas."); }
                }
                try (var s = c.prepareStatement("DELETE FROM reservas_sala WHERE sala_id=?")) { s.setLong(1, id); s.executeUpdate(); }
                try (var s = c.prepareStatement("DELETE FROM equipamentos WHERE sala_id=?")) { s.setLong(1, id); s.executeUpdate(); }
                try (var s = c.prepareStatement("DELETE FROM horarios_sala WHERE sala_id=?")) { s.setLong(1, id); s.executeUpdate(); }
                try (var s = c.prepareStatement("DELETE FROM salas_estudo WHERE id=?")) { s.setLong(1, id); s.executeUpdate(); }
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }

    public void cadastrarEquipamento(long salaId, String nome, boolean disponivel) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("INSERT INTO equipamentos(sala_id,nome,disponivel) VALUES (?,?,?)")) {
            s.setLong(1, salaId); s.setString(2, nome); s.setBoolean(3, disponivel);
            s.executeUpdate();
        }
    }

    public void atualizarEquipamento(long salaId, String nome, boolean disponivel) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("UPDATE equipamentos SET disponivel=? WHERE sala_id=? AND nome=?")) {
            s.setBoolean(1, disponivel); s.setLong(2, salaId); s.setString(3, nome);
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Equipamento não encontrado na sala.");
        }
    }

    public void removerEquipamento(long salaId, String nome) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("DELETE FROM equipamentos WHERE sala_id=? AND nome=?")) {
            s.setLong(1, salaId); s.setString(2, nome);
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Equipamento não encontrado na sala.");
        }
    }

    public void cadastrarHorario(long salaId, LocalTime inicio, LocalTime fim) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("INSERT INTO horarios_sala(sala_id,inicio,fim) VALUES (?,?,?)")) {
            s.setLong(1, salaId); s.setTime(2, Time.valueOf(inicio)); s.setTime(3, Time.valueOf(fim)); s.executeUpdate();
        } catch (SQLException e) { throw e; }
    }

    public void atualizarHorario(long salaId, LocalTime inicioAntigo, LocalTime fimAntigo, LocalTime inicioNovo, LocalTime fimNovo) throws SQLException {
        try (var c = fabrica.abrirConexao()) {
            c.setAutoCommit(false); bloquearOperacoes(c);
            try {
                try (var s = c.prepareStatement("UPDATE reservas_sala SET horario_inicio=?,horario_fim=? WHERE sala_id=? AND horario_inicio=? AND horario_fim=? AND status IN ('RESERVADA','EM_USO')")) {
                    s.setTime(1, Time.valueOf(inicioNovo)); s.setTime(2, Time.valueOf(fimNovo)); s.setLong(3, salaId);
                    s.setTime(4, Time.valueOf(inicioAntigo)); s.setTime(5, Time.valueOf(fimAntigo));
                    if (s.executeUpdate() > 0) throw new IllegalArgumentException("Não é possível atualizar um horário com reservas ativas.");
                }
                try (var s = c.prepareStatement("UPDATE horarios_sala SET inicio=?,fim=? WHERE sala_id=? AND inicio=? AND fim=?")) {
                    s.setTime(1, Time.valueOf(inicioNovo)); s.setTime(2, Time.valueOf(fimNovo)); s.setLong(3, salaId);
                    s.setTime(4, Time.valueOf(inicioAntigo)); s.setTime(5, Time.valueOf(fimAntigo));
                    if (s.executeUpdate() == 0) throw new IllegalArgumentException("Horário não encontrado.");
                }
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }

    public void removerHorario(long salaId, LocalTime inicio, LocalTime fim) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("DELETE FROM horarios_sala WHERE sala_id=? AND inicio=? AND fim=?")) {
            s.setLong(1, salaId); s.setTime(2, Time.valueOf(inicio)); s.setTime(3, Time.valueOf(fim));
            if (s.executeUpdate() == 0) throw new IllegalArgumentException("Horário não encontrado.");
        }
    }

    public long criarReserva(long leitorId, long salaId, LocalDate data, LocalTime inicio, LocalTime fim) throws SQLException {
        try (var c = fabrica.abrirConexao()) {
            c.setAutoCommit(false); bloquearOperacoes(c);
            try {
                try (var s = c.prepareStatement("SELECT status FROM salas_estudo WHERE id=? FOR UPDATE")) {
                    s.setLong(1, salaId);
                    try (var r = s.executeQuery()) {
                        if (!r.next()) throw new IllegalArgumentException("Sala não encontrada.");
                    }
                }
                try (var s = c.prepareStatement("SELECT 1 FROM horarios_sala WHERE sala_id=? AND inicio<=? AND fim>=? FOR UPDATE")) {
                    s.setLong(1, salaId); s.setTime(2, Time.valueOf(inicio)); s.setTime(3, Time.valueOf(fim));
                    try (var r = s.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Reserva fora do horário de funcionamento."); }
                }
                try (var s = c.prepareStatement("SELECT 1 FROM reservas_sala WHERE sala_id=? AND data=? AND status IN ('RESERVADA','EM_USO') AND horario_inicio < ? AND horario_fim > ? FOR UPDATE")) {
                    s.setLong(1, salaId); s.setDate(2, Date.valueOf(data)); s.setTime(3, Time.valueOf(fim)); s.setTime(4, Time.valueOf(inicio));
                    try (var r = s.executeQuery()) { if (r.next()) throw new IllegalArgumentException("Sala já reservada nesse intervalo."); }
                }
                try (var s = c.prepareStatement("SELECT 1 FROM reservas_sala WHERE leitor_id=? AND data=? AND status IN ('RESERVADA','EM_USO') AND horario_inicio < ? AND horario_fim > ? FOR UPDATE")) {
                    s.setLong(1, leitorId); s.setDate(2, Date.valueOf(data)); s.setTime(3, Time.valueOf(fim)); s.setTime(4, Time.valueOf(inicio));
                    try (var r = s.executeQuery()) { if (r.next()) throw new IllegalArgumentException("Usuário já possui reserva conflitante nesse intervalo."); }
                }
                long id;
                try (var s = c.prepareStatement("INSERT INTO reservas_sala(leitor_id,sala_id,data,horario_inicio,horario_fim,status) VALUES (?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    s.setLong(1, leitorId); s.setLong(2, salaId); s.setDate(3, Date.valueOf(data));
                    s.setTime(4, Time.valueOf(inicio)); s.setTime(5, Time.valueOf(fim)); s.setString(6, StatusReservaSala.RESERVADA.name()); s.executeUpdate();
                    try (var k = s.getGeneratedKeys()) { k.next(); id = k.getLong(1); }
                }
                sincronizarStatus(c);
                c.commit();
                return id;
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }

    public List<ReservaSala> listarReservas() throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM reservas_sala ORDER BY data, horario_inicio")) {
            return mapearReservas(c, s.executeQuery());
        }
    }

    public java.util.Optional<ReservaSala> buscarReservaPorId(long id) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM reservas_sala WHERE id=?")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) { return r.next() ? java.util.Optional.of(mapearReserva(c, r)) : java.util.Optional.empty(); }
        }
    }

    public List<ReservaSala> listarReservasPorUsuario(long usuarioId) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM reservas_sala WHERE leitor_id=? ORDER BY data, horario_inicio")) {
            s.setLong(1, usuarioId); return mapearReservas(c, s.executeQuery());
        }
    }

    public List<ReservaSala> listarReservasPorSala(long salaId) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM reservas_sala WHERE sala_id=? ORDER BY data, horario_inicio")) {
            s.setLong(1, salaId); return mapearReservas(c, s.executeQuery());
        }
    }

    public List<ReservaSala> listarReservasPorPeriodo(LocalDate inicio, LocalDate fim) throws SQLException {
        try (var c = fabrica.abrirConexao(); var s = c.prepareStatement("SELECT * FROM reservas_sala WHERE data BETWEEN ? AND ? ORDER BY data, horario_inicio")) {
            s.setDate(1, Date.valueOf(inicio)); s.setDate(2, Date.valueOf(fim)); return mapearReservas(c, s.executeQuery());
        }
    }

    public void realizarCheckIn(long reservaId, long leitorId, LocalTime hora) throws SQLException {
        try (var c = fabrica.abrirConexao()) { c.setAutoCommit(false); bloquearOperacoes(c); try {
            ReservaSala reserva;
            try (var s = c.prepareStatement("SELECT * FROM reservas_sala WHERE id=? FOR UPDATE")) { s.setLong(1, reservaId); try (var r=s.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Reserva não encontrada."); reserva=mapearReserva(c,r); } }
            if (reserva.getLeitor().getId() != leitorId) throw new IllegalArgumentException("Reserva pertence a outro usuário.");
            if (reserva.getStatus()!=StatusReservaSala.RESERVADA) throw new IllegalArgumentException("Reserva não está confirmada.");
            try(var s=c.prepareStatement("SELECT id FROM salas_estudo WHERE id=? FOR UPDATE")) {
                s.setLong(1,reserva.getSala().getId());try(var r=s.executeQuery()){r.next();}
            }
            try(var s=c.prepareStatement("SELECT 1 FROM reservas_sala WHERE sala_id=? AND status='EM_USO' AND id<>?")) {
                s.setLong(1,reserva.getSala().getId());s.setLong(2,reservaId);
                try(var r=s.executeQuery()){if(r.next())throw new IllegalArgumentException("Sala ainda está em uso.");}
            }
            if (LocalDate.now().isAfter(reserva.getData()) || LocalDate.now().isBefore(reserva.getData())) throw new IllegalArgumentException("Check-in permitido somente na data da reserva.");
            var instante=reserva.getData().atTime(hora);
            var inicio=reserva.getData().atTime(reserva.getHorario().getInicio());
            if (instante.isBefore(inicio.minusMinutes(15)) || instante.isAfter(inicio.plusMinutes(15)) || !hora.isBefore(reserva.getHorario().getFim())) throw new IllegalArgumentException("Fora da janela de check-in.");
            try (var s=c.prepareStatement("UPDATE reservas_sala SET hora_check_in=?,status='EM_USO' WHERE id=?")) { s.setTime(1,Time.valueOf(hora)); s.setLong(2,reservaId); s.executeUpdate(); }
            try (var s=c.prepareStatement("UPDATE salas_estudo SET status='OCUPADA' WHERE id=?")) { s.setLong(1,reserva.getSala().getId()); s.executeUpdate(); }
            c.commit();
        } catch(SQLException|RuntimeException e){c.rollback();throw e;} }
    }

    public void realizarCheckOut(long reservaId, long leitorId, LocalTime hora) throws SQLException {
        try (var c=fabrica.abrirConexao()) { c.setAutoCommit(false); bloquearOperacoes(c); try {
            ReservaSala reserva;
            try (var s=c.prepareStatement("SELECT * FROM reservas_sala WHERE id=? FOR UPDATE")) { s.setLong(1,reservaId); try(var r=s.executeQuery()){if(!r.next())throw new IllegalArgumentException("Reserva não encontrada."); reserva=mapearReserva(c,r);} }
            if(reserva.getLeitor().getId()!=leitorId) throw new IllegalArgumentException("Reserva pertence a outro usuário.");
            if(reserva.getStatus()!=StatusReservaSala.EM_USO || reserva.getHoraCheckIn()==null) throw new IllegalArgumentException("É necessário realizar check-in antes do check-out.");
            if(hora.isBefore(reserva.getHoraCheckIn())) throw new IllegalArgumentException("Horário de saída inválido.");
            try(var s=c.prepareStatement("UPDATE reservas_sala SET hora_check_out=?,status='FINALIZADA' WHERE id=?")){s.setTime(1,Time.valueOf(hora));s.setLong(2,reservaId);s.executeUpdate();}
            sincronizarStatus(c);
            c.commit();
        }catch(SQLException|RuntimeException e){c.rollback();throw e;} }
    }

    public void cancelarReserva(long reservaId, long leitorId) throws SQLException {
        try(var c=fabrica.abrirConexao()){c.setAutoCommit(false); bloquearOperacoes(c);try{
            ReservaSala reserva;
            try(var s=c.prepareStatement("SELECT * FROM reservas_sala WHERE id=? FOR UPDATE")){s.setLong(1,reservaId);try(var r=s.executeQuery()){if(!r.next())throw new IllegalArgumentException("Reserva não encontrada.");reserva=mapearReserva(c,r);}}
            if(reserva.getLeitor().getId()!=leitorId)throw new IllegalArgumentException("Reserva pertence a outro usuário.");
            if(reserva.getStatus()!=StatusReservaSala.RESERVADA)throw new IllegalArgumentException("Somente reservas pendentes podem ser canceladas.");
            try(var s=c.prepareStatement("UPDATE reservas_sala SET status='CANCELADA' WHERE id=?")){s.setLong(1,reservaId);s.executeUpdate();}
            sincronizarStatus(c);
            c.commit();
        }catch(SQLException|RuntimeException e){c.rollback();throw e;} }
    }

    public void expirarReservasNaoUtilizadas(LocalDate data, LocalTime hora) throws SQLException {
        try(var c=fabrica.abrirConexao()) {
            c.setAutoCommit(false); bloquearOperacoes(c);
            try {
                try(var s=c.prepareStatement("UPDATE reservas_sala SET status='EXPIRADA' WHERE status='RESERVADA' AND (data<? OR (data=? AND horario_fim<=?))")){
                    s.setDate(1,Date.valueOf(data));s.setDate(2,Date.valueOf(data));s.setTime(3,Time.valueOf(hora));s.executeUpdate();
                }
                try(var s=c.prepareStatement("SELECT r.id,r.data,r.horario_fim,r.hora_check_in,s.tempo_maximo_permanencia FROM reservas_sala r JOIN salas_estudo s ON s.id=r.sala_id WHERE r.status='EM_USO' FOR UPDATE");var r=s.executeQuery()) {
                    while(r.next()) {
                        var dia=r.getDate("data").toLocalDate();
                        var fim=dia.atTime(r.getTime("horario_fim").toLocalTime());
                        var limite=dia.atTime(r.getTime("hora_check_in").toLocalTime()).plusMinutes(r.getInt("tempo_maximo_permanencia"));
                        if(limite.isBefore(fim))fim=limite;
                        if(!data.atTime(hora).isBefore(fim)) {
                            try(var u=c.prepareStatement("UPDATE reservas_sala SET status='FINALIZADA',hora_check_out=? WHERE id=?")) {u.setTime(1,Time.valueOf(fim.toLocalTime()));u.setLong(2,r.getLong("id"));u.executeUpdate();}
                        }
                    }
                }
                sincronizarStatus(c);c.commit();
            } catch(SQLException|RuntimeException e) {c.rollback();throw e;}
        }
    }

    private void sincronizarStatus(Connection c) throws SQLException {
        try(var s=c.prepareStatement("UPDATE salas_estudo s SET status=CASE WHEN EXISTS (SELECT 1 FROM reservas_sala r WHERE r.sala_id=s.id AND r.status='EM_USO') THEN 'OCUPADA' WHEN EXISTS (SELECT 1 FROM reservas_sala r WHERE r.sala_id=s.id AND r.status='RESERVADA') THEN 'RESERVADA' ELSE 'LIVRE' END")) {s.executeUpdate();}
    }

    private void bloquearOperacoes(Connection c) throws SQLException {
        try(var s=c.prepareStatement("SELECT id FROM controle_operacoes WHERE id=1 FOR UPDATE");var r=s.executeQuery()) {
            if(!r.next())throw new SQLException("Controle de operações não inicializado.");
        }
    }

    private SalaEstudo mapearSala(Connection c, ResultSet r) throws SQLException {
        SalaEstudo sala = new SalaEstudo(r.getLong("id"), r.getString("identificacao"), r.getInt("capacidade"), r.getInt("tempo_maximo_permanencia"));
        sala.definirStatus(StatusSala.valueOf(r.getString("status")));
        try(var s=c.prepareStatement("SELECT * FROM equipamentos WHERE sala_id=? ORDER BY nome")){s.setLong(1,sala.getId());try(var e=s.executeQuery()){while(e.next())sala.adicionarEquipamento(new Equipamento(e.getString("nome"),e.getBoolean("disponivel")));}}
        try(var s=c.prepareStatement("SELECT * FROM horarios_sala WHERE sala_id=? ORDER BY inicio,fim")){s.setLong(1,sala.getId());try(var h=s.executeQuery()){while(h.next())sala.adicionarHorario(new HorarioSala(h.getTime("inicio").toLocalTime(),h.getTime("fim").toLocalTime()));}}
        return sala;
    }

    private List<ReservaSala> mapearReservas(Connection c, ResultSet r) throws SQLException {
        List<ReservaSala> reservas=new ArrayList<>();while(r.next())reservas.add(mapearReserva(c,r));return reservas;
    }

    private ReservaSala mapearReserva(Connection c, ResultSet r) throws SQLException {
        var usuario=usuarios.buscarPorId(r.getLong("leitor_id")).orElseThrow(() -> new SQLException("Usuário da reserva não encontrado."));
        if(!(usuario instanceof Leitor leitor))throw new SQLException("Reserva associada a usuário que não é leitor.");
        SalaEstudo sala;
        try(var s=c.prepareStatement("SELECT * FROM salas_estudo WHERE id=?")){s.setLong(1,r.getLong("sala_id"));try(var sr=s.executeQuery()){if(!sr.next())throw new SQLException("Sala da reserva não encontrada.");sala=mapearSala(c,sr);}}
        HorarioSala horario=new HorarioSala(r.getTime("horario_inicio").toLocalTime(),r.getTime("horario_fim").toLocalTime());
        ReservaSala reserva=new ReservaSala(r.getLong("id"),leitor,sala,r.getDate("data").toLocalDate(),horario);
        reserva.definirStatus(StatusReservaSala.valueOf(r.getString("status")));
        reserva.definirHorarios(r.getTime("hora_check_in")==null?null:r.getTime("hora_check_in").toLocalTime(),r.getTime("hora_check_out")==null?null:r.getTime("hora_check_out").toLocalTime());
        return reserva;
    }
}
