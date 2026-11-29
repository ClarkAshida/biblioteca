package com.imd.exception;

/* Violação de uma regra de negócio das reservas de material. */
public class ReservaInvalidaException extends RuntimeException {

    public ReservaInvalidaException(String mensagem) {
        super(mensagem);
    }
}