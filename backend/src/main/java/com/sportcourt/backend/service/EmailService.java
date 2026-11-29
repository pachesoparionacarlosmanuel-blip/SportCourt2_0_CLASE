package com.sportcourt.backend.service;

/**
 * Envío de correos con los códigos de verificación.
 * La implementación real es SmtpEmailService; los tests usan una falsa.
 */
public interface EmailService {

    void enviarCodigoRegistro(String destinatario, String nombre, String codigo, int minutosValidez);

    void enviarCodigoRecuperacion(String destinatario, String codigo, int minutosValidez);
}
