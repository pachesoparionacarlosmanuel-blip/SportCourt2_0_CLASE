package com.sportcourt.backend;

import com.sportcourt.backend.service.EmailService;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * EmailService falso para el perfil "test": en vez de enviar por SMTP guarda
 * en memoria el último código enviado a cada correo, para que los tests lo
 * lean como lo haría el usuario en su bandeja. Ningún test usa la red.
 *
 * Está en el paquete raíz para que el escaneo de componentes de la app lo
 * encuentre en todos los @SpringBootTest con perfil "test", y @Primary para
 * reemplazar a SmtpEmailService.
 */
@Component
@Primary
@Profile("test")
public class FakeEmailService implements EmailService {

    private final Map<String, String> ultimoCodigo = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> envios = new ConcurrentHashMap<>();

    @Override
    public void enviarCodigoRegistro(String destinatario, String nombre, String codigo, int minutosValidez) {
        registrar(destinatario, codigo);
    }

    @Override
    public void enviarCodigoRecuperacion(String destinatario, String codigo, int minutosValidez) {
        registrar(destinatario, codigo);
    }

    private void registrar(String destinatario, String codigo) {
        ultimoCodigo.put(destinatario, codigo);
        envios.computeIfAbsent(destinatario, k -> new AtomicInteger()).incrementAndGet();
    }

    /** Último código enviado a ese correo, o null si nunca se le envió nada. */
    public String ultimoCodigo(String destinatario) {
        return ultimoCodigo.get(destinatario);
    }

    /** Cuántos correos se enviaron a esa dirección. */
    public int envios(String destinatario) {
        AtomicInteger total = envios.get(destinatario);
        return total == null ? 0 : total.get();
    }
}
