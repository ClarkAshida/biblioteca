package com.imd.repository;

import com.imd.infraestrutura.banco.*;
import com.imd.model.acervo.*;
import java.sql.*;
import java.util.*;

public final class AcervoRepository {
    private final Banco banco;
    public AcervoRepository(FabricaConexoes fabrica) { this(new Banco(fabrica)); }
    public AcervoRepository(Banco banco) { this.banco=banco; }
    public Banco getBanco() { return banco; }
    public List<Material> listar() throws SQLException {
        return banco.transacao(() -> banco.ler("SELECT * FROM materiais ORDER BY id", this::mapear));
    }
    public Material buscar(long id) throws SQLException {
        return banco.transacao(() -> {
            Material material=banco.ler("SELECT * FROM materiais WHERE id=?",this::mapear,id).stream().findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Material não encontrado."));
            for(var reserva:new ReservaMaterialRepositoryJdbc(banco).buscarPorMaterial(id))material.adicionarReserva(reserva);
            return material;
        });
    }
    private Material mapear(ResultSet r) throws SQLException {
        long id=r.getLong("id");
        if (r.getString("tipo").equals("EBOOK")) return new EBook(id,r.getString("titulo"),r.getString("autor"),r.getString("isbn"),r.getInt("licencas_totais"),r.getInt("licencas_em_uso"));
        if (!r.getString("tipo").equals("FISICO")) throw new SQLException("Tipo de material desconhecido.");
        var livro=new LivroFisico(id,r.getString("titulo"),r.getString("autor"),r.getString("isbn"));
        for (Exemplar e:banco.ler("SELECT * FROM exemplares WHERE livro_id=? ORDER BY codigo",ex->new Exemplar(ex.getString("codigo"),livro,ex.getBoolean("emprestado")),id)) livro.adicionarExemplar(e);
        return livro;
    }
    public long cadastrar(String titulo,String autor,String isbn,Integer licencas,List<String> codigos) throws SQLException {
        return banco.transacao(() -> {
            long id=banco.inserir("INSERT INTO materiais(tipo,titulo,autor,isbn,licencas_totais,licencas_em_uso) VALUES (?,?,?,?,?,?)",licencas==null?"FISICO":"EBOOK",titulo,autor,isbn,licencas,licencas==null?null:0);
            for(String codigo:codigos) banco.atualizar("INSERT INTO exemplares(codigo,livro_id) VALUES (?,?)",codigo,id);
            return id;
        });
    }
    public void adicionarExemplar(long id,String codigo) throws SQLException {
        banco.transacao(() -> {
            if (!(buscar(id) instanceof LivroFisico)) throw new IllegalArgumentException("Livro físico não encontrado.");
            banco.atualizar("INSERT INTO exemplares(codigo,livro_id) VALUES (?,?)",codigo,id); return null;
        });
    }
    public void editar(long id,String titulo,String autor,String isbn,Integer licencas) throws SQLException {
        banco.transacao(() -> {
            Material m=buscar(id);
            if (m instanceof EBook e) {
                long reservadas=banco.contar("SELECT COUNT(*) FROM reservas_material WHERE material_id=? AND status='DISPONIVEL'",id);
                if(licencas==null || licencas<e.getLicencasEmUso()+reservadas) throw new IllegalArgumentException("Licenças não podem ficar abaixo das utilizadas ou reservadas.");
                banco.atualizar("UPDATE materiais SET licencas_totais=? WHERE id=?",licencas,id);
            } else if(licencas!=null) throw new IllegalArgumentException("Livro físico não possui licenças.");
            banco.atualizar("UPDATE materiais SET titulo=?,autor=?,isbn=? WHERE id=?",titulo,autor,isbn,id); return null;
        });
    }
    public void excluirExemplar(String codigo) throws SQLException {
        banco.transacao(() -> {
            var ids=banco.ler("SELECT livro_id FROM exemplares WHERE codigo=? AND emprestado=FALSE",r->r.getLong(1),codigo);
            if(ids.isEmpty()) throw new IllegalArgumentException("Exemplar inexistente ou emprestado.");
            long id=ids.getFirst();
            long total=banco.contar("SELECT COUNT(*) FROM exemplares WHERE livro_id=?",id);
            long livres=banco.contar("SELECT COUNT(*) FROM exemplares WHERE livro_id=? AND emprestado=FALSE",id);
            long reservados=banco.contar("SELECT COUNT(*) FROM reservas_material WHERE material_id=? AND status='DISPONIVEL'",id);
            if(total<=1 || livres<=reservados) throw new IllegalArgumentException("Último exemplar ou unidade destinada à fila de reservas.");
            banco.atualizar("DELETE FROM exemplares WHERE codigo=?",codigo); return null;
        });
    }
    public void excluir(long id) throws SQLException {
        banco.transacao(() -> {
            Material m=buscar(id);
            if((m instanceof EBook e && e.getLicencasEmUso()>0) || (m instanceof LivroFisico l && l.getExemplares().stream().anyMatch(Exemplar::isEmprestado))) throw new IllegalArgumentException("Material em uso.");
            banco.atualizar("DELETE FROM exemplares WHERE livro_id=?",id);
            banco.atualizar("DELETE FROM materiais WHERE id=?",id); return null;
        });
    }
}
