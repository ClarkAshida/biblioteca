package com.imd.service;

import com.imd.model.acervo.Material;
import com.imd.repository.AcervoRepository;
import java.sql.SQLException;
import java.util.List;

public final class AcervoService implements DisponibilidadeMaterial {
    private final AcervoRepository repository;
    private final ReservaMaterialService reservas;
    public AcervoService(AcervoRepository repository) {
        this.repository = repository;
        this.reservas = new ReservaMaterialService(new com.imd.repository.ReservaMaterialRepositoryJdbc(repository.getBanco()), this);
    }
    public com.imd.infraestrutura.banco.Banco getBanco() { return repository.getBanco(); }
    public ReservaMaterialService getReservas() { return reservas; }
    public int unidadesReservadas(long material) throws SQLException {
        return getBanco().transacao(() -> reservas.unidadesReservadas(material));
    }
    public Material buscar(long id) throws SQLException { return repository.buscar(id); }
    public boolean disponivelPara(long material,long leitor) throws SQLException {
        return getBanco().transacao(() -> {
            reservas.processarExpiracoes(); reservas.materialLiberado(material);
            boolean propria=reservas.consultarPorLeitor(leitor).stream().anyMatch(r->r.getMaterialId()==material && r.getStatus()==com.imd.enums.StatusReservaMaterial.DISPONIVEL);
            return unidadesLivres(material)-reservas.unidadesReservadas(material)+(propria?1:0)>0;
        });
    }
    @Override public int unidadesLivres(long id) {
        try {
            Material material=buscar(id);
            if(material instanceof com.imd.model.acervo.LivroFisico livro)
                return (int) livro.getExemplares().stream().filter(e -> !e.isEmprestado()).count();
            var ebook=(com.imd.model.acervo.EBook) material;
            return ebook.getLicencasTotais()-ebook.getLicencasEmUso();
        } catch(SQLException e) { throw new com.imd.exception.FalhaPersistenciaException("Falha ao consultar disponibilidade.",e); }
    }
    public List<Material> listar() throws SQLException { return repository.listar(); }

    private String texto(String valor, int limite) {
        if (valor == null || valor.isBlank() || valor.strip().length() > limite)
            throw new IllegalArgumentException("Campo obrigatório; tamanho máximo: " + limite + ".");
        return valor.strip();
    }
    private void licencas(int total) {
        if (total < 1) throw new IllegalArgumentException("Informe pelo menos uma licença.");
    }
    public long cadastrarLivro(String titulo, String autor, String isbn, List<String> codigos) throws SQLException {
        if (codigos == null || codigos.isEmpty()) throw new IllegalArgumentException("Informe pelo menos um exemplar.");
        var normalizados = codigos.stream().map(c -> texto(c, 50)).toList();
        if (normalizados.stream().distinct().count() != normalizados.size()) throw new IllegalArgumentException("Códigos de exemplares duplicados.");
        return repository.cadastrar(texto(titulo,255), texto(autor,200), texto(isbn,30), null, normalizados);
    }
    public long cadastrarEbook(String titulo, String autor, String isbn, int total) throws SQLException {
        licencas(total);
        return repository.cadastrar(texto(titulo,255), texto(autor,200), texto(isbn,30), total, List.of());
    }
    public void editar(long id, String titulo, String autor, String isbn, Integer total) throws SQLException {
        if (total != null) licencas(total);
        getBanco().transacao(() -> {
            reservas.processarExpiracoes();
            repository.editar(id, texto(titulo,255), texto(autor,200), texto(isbn,30), total);
            reservas.materialLiberado(id); return null;
        });
    }
    public void adicionarExemplar(long id, String codigo) throws SQLException {
        getBanco().transacao(() -> {
            repository.adicionarExemplar(id,texto(codigo,50)); reservas.materialLiberado(id); return null;
        });
    }
    public void excluirExemplar(String codigo) throws SQLException { repository.excluirExemplar(texto(codigo,50)); }
    public void excluir(long id) throws SQLException { repository.excluir(id); }
}
