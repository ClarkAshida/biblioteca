package com.imd.service;

/**
 * Contrato que o restante do sistema (acervo e empréstimos) deve implementar.
 * Isola a fila de reservas das classes Material, LivroFisico e EBook.
 */
@FunctionalInterface
public interface DisponibilidadeMaterial {

    /**
     * Livro físico: exemplares que não estão emprestados.
     * E-book: licenças simultâneas ainda não usadas.
     * Não deve descontar as reservas DISPONIVEL; a fila faz esse desconto.
     */
    int unidadesLivres(long materialId);
}