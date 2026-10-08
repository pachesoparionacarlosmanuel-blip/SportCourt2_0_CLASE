package com.sportcourt.backend.exception;

/**
 * Código de verificación incorrecto, expirado, ya usado o bloqueado por
 * demasiados intentos. Responde 400.
 */
public class CodigoInvalidoException extends BusinessException {

    public CodigoInvalidoException(String message) {
        super(message);
    }
}
