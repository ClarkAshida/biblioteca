package com.imd.service;

import com.imd.model.acervo.Exemplar;
import com.imd.model.acervo.LivroFisico;
import com.imd.repository.AcervoRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class AcervoFisicoService {

    private final AcervoRepository acervoRepository;

    public AcervoFisicoService(AcervoRepository acervoRepository) {
        this.acervoRepository = acervoRepository;
    }

    public List<LivroFisico> listarLivrosFisicos() throws SQLException {
        return acervoRepository.listar().stream()
                .filter(LivroFisico.class::isInstance)
                .map(LivroFisico.class::cast)
                .toList();
    }

    public Optional<LivroFisico> buscarLivroPorId(long materialId) throws SQLException {
        return acervoRepository.listar().stream()
                .filter(m -> m.getId() != null && m.getId() == materialId)
                .filter(LivroFisico.class::isInstance)
                .map(LivroFisico.class::cast)
                .findFirst();
    }

    public Optional<Exemplar> buscarExemplarDisponivel(long materialId) throws SQLException {
        Optional<LivroFisico> livroOpt = buscarLivroPorId(materialId);
        if (livroOpt.isEmpty()) {
            return Optional.empty();
        }
        return livroOpt.get().getExemplares().stream()
                .filter(ex -> !ex.isEmprestado())
                .findFirst();
    }

    public int contarExemplaresLivres(long materialId) throws SQLException {
        Optional<LivroFisico> livroOpt = buscarLivroPorId(materialId);
        if (livroOpt.isEmpty()) {
            return 0;
        }
        return (int) livroOpt.get().getExemplares().stream()
                .filter(ex -> !ex.isEmprestado())
                .count();
    }
}