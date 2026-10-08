package com.sportcourt.backend.controller;

import com.sportcourt.backend.FakeEmailService;
import com.sportcourt.backend.model.Usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test de integración HTTP real (sin mocks, H2) de la recuperación de
 * contraseña: POST /api/password/solicitar-codigo y
 * POST /api/password/restablecer. El correo lo captura FakeEmailService.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RecuperacionPasswordControllerTest extends AbstractControllerTest {

    private static final String MENSAJE_GENERICO =
            "Si el correo está registrado, recibirás un código de recuperación.";
    private static final String CLAVE_VIEJA = "ClaveVieja123";
    private static final String CLAVE_NUEVA = "ClaveNueva456";

    @Autowired
    private FakeEmailService emailService;

    private String emailUnico() {
        return "recuperacion-" + UUID.randomUUID().toString().substring(0, 8) + "@outlook.com";
    }

    private HttpResponse<String> solicitarCodigo(String email) throws Exception {
        return mutate(sesionAnonima(), "POST", "/api/password/solicitar-codigo", Map.of("email", email));
    }

    private HttpResponse<String> restablecer(String email, String codigo, String password, String confirmar)
            throws Exception {
        return mutate(sesionAnonima(), "POST", "/api/password/restablecer", Map.of(
                "email", email,
                "codigo", codigo,
                "password", password,
                "confirmarPassword", confirmar));
    }

    private int loginStatus(String email, String password) throws Exception {
        return mutate(sesionAnonima(), "POST", "/api/login",
                Map.of("email", email, "password", password)).statusCode();
    }

    private String codigoIncorrecto(String correcto) {
        return correcto.equals("000000") ? "111111" : "000000";
    }

    @Test
    @DisplayName("Recuperación completa: código, nueva contraseña en BCrypt, login con la nueva y no con la vieja")
    void recuperacionCompleta() throws Exception {
        String email = emailUnico();
        crearUsuario(email, CLAVE_VIEJA, "usuario");

        HttpResponse<String> solicitud = solicitarCodigo(email);
        assertEquals(202, solicitud.statusCode(), solicitud.body());
        assertEquals(MENSAJE_GENERICO, json(solicitud).get("message").asText());

        String codigo = emailService.ultimoCodigo(email);
        assertNotNull(codigo, "Se debió enviar un código al correo del usuario");

        HttpResponse<String> response = restablecer(email, codigo, CLAVE_NUEVA, CLAVE_NUEVA);
        assertEquals(200, response.statusCode(), response.body());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        assertTrue(usuario.getPassword().startsWith("$2"), "La nueva contraseña debe guardarse con BCrypt");
        assertNotEquals(CLAVE_NUEVA, usuario.getPassword());
        assertTrue(passwordEncoder.matches(CLAVE_NUEVA, usuario.getPassword()));

        assertEquals(200, loginStatus(email, CLAVE_NUEVA));
        assertEquals(401, loginStatus(email, CLAVE_VIEJA));
    }

    @Test
    @DisplayName("Correo no registrado: misma respuesta genérica y ningún correo enviado")
    void correoNoRegistrado() throws Exception {
        String email = emailUnico();

        HttpResponse<String> response = solicitarCodigo(email);

        assertEquals(202, response.statusCode());
        assertEquals(MENSAJE_GENERICO, json(response).get("message").asText());
        assertEquals(0, emailService.envios(email));
    }

    @Test
    @DisplayName("Administrador: respuesta genérica, no recibe código y su contraseña no cambia")
    void administradorNoRecibeCodigo() throws Exception {
        String email = "MariaLopez_Administrador@sportcourt.com.pe";
        crearUsuario(email, "AdminPass123", "admin");

        HttpResponse<String> response = solicitarCodigo(email);

        assertEquals(202, response.statusCode());
        assertEquals(MENSAJE_GENERICO, json(response).get("message").asText());
        assertEquals(0, emailService.envios(email));
        assertEquals(0, emailService.envios(email.toLowerCase()));

        HttpResponse<String> intento = restablecer(email, "123456", CLAVE_NUEVA, CLAVE_NUEVA);
        assertEquals(400, intento.statusCode(), intento.body());

        // El login actual del administrador sigue funcionando igual.
        Session admin = login(email, "AdminPass123");
        assertEquals(200, get(admin, "/api/usuarios").statusCode());
    }

    @Test
    @DisplayName("Código incorrecto: 400 y la contraseña no cambia")
    void codigoIncorrecto() throws Exception {
        String email = emailUnico();
        crearUsuario(email, CLAVE_VIEJA, "usuario");
        assertEquals(202, solicitarCodigo(email).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        HttpResponse<String> response = restablecer(email, codigoIncorrecto(codigo), CLAVE_NUEVA, CLAVE_NUEVA);

        assertEquals(400, response.statusCode(), response.body());
        assertEquals(200, loginStatus(email, CLAVE_VIEJA));
    }

    @Test
    @DisplayName("Código de un solo uso: no sirve para un segundo cambio")
    void codigoDeUnSoloUso() throws Exception {
        String email = emailUnico();
        crearUsuario(email, CLAVE_VIEJA, "usuario");
        assertEquals(202, solicitarCodigo(email).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        assertEquals(200, restablecer(email, codigo, CLAVE_NUEVA, CLAVE_NUEVA).statusCode());
        assertEquals(400, restablecer(email, codigo, "OtraClave789", "OtraClave789").statusCode());
        assertEquals(200, loginStatus(email, CLAVE_NUEVA));
    }

    @Test
    @DisplayName("Contraseñas que no coinciden: 409 y el código sigue sin usarse")
    void contrasenasNoCoinciden() throws Exception {
        String email = emailUnico();
        crearUsuario(email, CLAVE_VIEJA, "usuario");
        assertEquals(202, solicitarCodigo(email).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        assertEquals(409, restablecer(email, codigo, CLAVE_NUEVA, CLAVE_NUEVA + "x").statusCode());
        assertEquals(200, restablecer(email, codigo, CLAVE_NUEVA, CLAVE_NUEVA).statusCode());
    }

    @Test
    @DisplayName("Pedir otro código de inmediato: respuesta genérica igual (no revela el límite) y no se reenvía")
    void reenvioInmediatoNoRevelaNada() throws Exception {
        String email = emailUnico();
        crearUsuario(email, CLAVE_VIEJA, "usuario");
        assertEquals(202, solicitarCodigo(email).statusCode());

        HttpResponse<String> segundo = solicitarCodigo(email);

        assertEquals(202, segundo.statusCode(), segundo.body());
        assertEquals(MENSAJE_GENERICO, json(segundo).get("message").asText());
        assertEquals(1, emailService.envios(email));
    }

    @Test
    @DisplayName("Sin token CSRF: 403")
    void sinCsrf() throws Exception {
        HttpResponse<String> response = mutate(null, "POST", "/api/password/solicitar-codigo",
                Map.of("email", emailUnico()));

        assertEquals(403, response.statusCode());
    }
}
