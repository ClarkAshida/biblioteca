package com.imd.repository;

import com.imd.enums.StatusReservaMaterial;
import com.imd.infraestrutura.banco.Banco;
import com.imd.model.reserva.ReservaMaterial;
import java.sql.*;
import java.util.*;

public final class ReservaMaterialRepositoryJdbc implements ReservaMaterialRepository {
    private final Banco banco;
    public ReservaMaterialRepositoryJdbc(Banco banco) { this.banco=banco; }
    private <T> T executar(Banco.Trabalho<T> trabalho) {
        try { return banco.transacao(trabalho); }
        catch(SQLException e) { throw new com.imd.exception.FalhaPersistenciaException("Não foi possível persistir a fila de reservas. A operação foi revertida.",e); }
    }
    public long proximoId() { return executar(() -> Math.max(banco.contar("SELECT NEXT VALUE FOR seq_reservas_material"),banco.contar("SELECT COALESCE(MAX(id),0)+1 FROM reservas_material"))); }
    public void salvar(ReservaMaterial r) {
        executar(() -> {
            banco.atualizar("MERGE INTO reservas_material(id,leitor_id,material_id,data_solicitacao,posicao_fila,prazo_retirada,status) KEY(id) VALUES (?,?,?,?,?,?,?)",
                    r.getId(),r.getLeitorId(),r.getMaterialId(),Timestamp.from(r.getDataSolicitacao()),0,
                    r.getPrazoRetirada()==null?null:Timestamp.from(r.getPrazoRetirada()),r.getStatus().name());
            var fila=buscarPorMaterial(r.getMaterialId());
            int posicao=0;
            for(var item:fila) banco.atualizar("UPDATE reservas_material SET posicao_fila=? WHERE id=?",item.getStatus().estaAtiva()?++posicao:0,item.getId());
            return null;
        });
    }
    private ReservaMaterial mapear(ResultSet r) throws SQLException {
        var prazo=r.getTimestamp("prazo_retirada");
        return ReservaMaterial.restaurar(r.getLong("id"),r.getLong("leitor_id"),r.getLong("material_id"),r.getTimestamp("data_solicitacao").toInstant(),prazo==null?null:prazo.toInstant(),StatusReservaMaterial.valueOf(r.getString("status")));
    }
    private List<ReservaMaterial> buscar(String filtro,Object... args) {
        return executar(() -> banco.ler("SELECT * FROM reservas_material WHERE "+filtro+" ORDER BY data_solicitacao,id",this::mapear,args));
    }
    public Optional<ReservaMaterial> buscarPorId(long id) { return buscar("id=?",id).stream().findFirst(); }
    public List<ReservaMaterial> buscarPorMaterial(long id) { return buscar("material_id=?",id); }
    public List<ReservaMaterial> buscarPorLeitor(long id) { return buscar("leitor_id=?",id); }
    public List<ReservaMaterial> buscarPorStatus(StatusReservaMaterial status) { return buscar("status=?",status.name()); }
    public boolean existeReservaAtiva(long leitor,long material) {
        return !buscar("leitor_id=? AND material_id=? AND status IN ('AGUARDANDO','DISPONIVEL')",leitor,material).isEmpty();
    }
}
