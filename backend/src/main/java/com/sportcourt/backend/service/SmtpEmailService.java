package com.sportcourt.backend.service;

import com.sportcourt.backend.exception.ServicioCorreoException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envía los códigos por SMTP (Gmail u otro proveedor).
 *
 * Host, usuario y contraseña de aplicación llegan solo por variables de
 * entorno (ver application.properties y .env.example). El código nunca se
 * escribe en los logs.
 */
@Service
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String username;
    private final String from;

    public SmtpEmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.username:}") String username,
            @Value("${sportcourt.mail.from:}") String from) {
        this.mailSenderProvider = mailSenderProvider;
        this.username = username;
        this.from = from;
    }

    @Override
    public void enviarCodigoRegistro(String destinatario, String nombre, String codigo, int minutosValidez) {
        enviar(destinatario,
                "SportCourt Perú - Código de verificación",
                "Hola " + nombre + ",\n\n"
                        + "Tu código para verificar tu correo en SportCourt Perú es:\n\n"
                        + "    " + codigo + "\n\n"
                        + "El código vence en " + minutosValidez + " minutos y solo puede usarse una vez.\n"
                        + "Si no solicitaste este registro, ignora este mensaje.\n\n"
                        + "SportCourt Perú");
    }

    @Override
    public void enviarCodigoRecuperacion(String destinatario, String codigo, int minutosValidez) {
        enviar(destinatario,
                "SportCourt Perú - Recuperación de contraseña",
                "Hola,\n\n"
                        + "Tu código para restablecer la contraseña de SportCourt Perú es:\n\n"
                        + "    " + codigo + "\n\n"
                        + "El código vence en " + minutosValidez + " minutos y solo puede usarse una vez.\n"
                        + "Si no solicitaste este cambio, ignora este mensaje: tu contraseña no cambiará.\n\n"
                        + "SportCourt Perú");
    }

    private void enviar(String destinatario, String asunto, String cuerpo) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || username.isBlank() || from.isBlank()) {
            throw new ServicioCorreoException(
                    "El servicio de correo no está configurado. Contacta al administrador.");
        }

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(from);
        mensaje.setTo(destinatario);
        mensaje.setSubject(asunto);
        mensaje.setText(cuerpo);

        try {
            mailSender.send(mensaje);
        } catch (MailException e) {
            log.error("No se pudo enviar el correo \"{}\": {}", asunto, e.getMessage());
            throw new ServicioCorreoException("No se pudo enviar el correo. Inténtalo más tarde.", e);
        }
    }
}
