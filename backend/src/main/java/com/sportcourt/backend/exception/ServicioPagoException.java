package com.sportcourt.backend.exception;

public class ServicioPagoException extends RuntimeException {
    public ServicioPagoException(String message, Throwable cause) {
        super(message, cause);
    }
}
