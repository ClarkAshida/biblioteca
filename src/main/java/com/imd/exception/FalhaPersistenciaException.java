package com.imd.exception;

public class FalhaPersistenciaException extends BibliotecaException {
    public FalhaPersistenciaException(String mensagem, Throwable causa) { super(mensagem, causa); }
}
