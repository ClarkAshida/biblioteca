package com.imd.exception;

public class CredenciaisInvalidasException extends BibliotecaException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
