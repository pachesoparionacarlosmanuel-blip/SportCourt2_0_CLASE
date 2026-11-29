package com.sportcourt.backend.exception;

/**
 * El correo no se pudo enviar (SMTP sin configurar o caído). Responde 503.
 */
public class ServicioCorreoException extends RuntimeException {

    public ServicioCorreoException(String message) {
        super(message);
    }

    public ServicioCorreoException(String message, Throwable cause) {
        super(message, cause);
    }
}
