package com.sportcourt.backend.exception;

/**
 * Se superó el límite de envíos de códigos. Responde 429.
 */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
