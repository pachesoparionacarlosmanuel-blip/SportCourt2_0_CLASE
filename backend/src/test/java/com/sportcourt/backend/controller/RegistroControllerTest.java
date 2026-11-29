package com.sportcourt.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportcourt.backend.FakeEmailService;
import com.sportcourt.backend.model.CodigoVerificacion;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.CodigoVerificacionRepository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test de integración HTTP real (sin mocks, H2) del registro público con
 * verificación de correo: POST /api/registro/solicitar-codigo y
 * POST /api/registro/verificar. El correo lo captura FakeEmailService.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RegistroControllerTest extends AbstractControllerTest {

    private static final String PASSWORD = "ClaveSegura123";

    @Autowired
    private FakeEmailService emailService;

    @Autowired
    private CodigoVerificacionRepository codigoRepository;

    private String emailUnico(String dominio) {
        return "registro-" + UUID.randomUUID().toString().substring(0, 8) + "@" + dominio;
    }

    private Map<String, Object> solicitud(String nombre, String email, String password, String confirmar) {
        Map<String, Object> body = new HashMap<>();
        String[] partesNombre = nombre.trim().split("\\s+", 2);
        String sufijo = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        body.put("dni", String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000)));
        body.put("nombres", partesNombre[0]);
        body.put("apellidos", partesNombre.length > 1 ? partesNombre[1] : "Prueba");
        body.put("usuario", "registro" + sufijo);
        body.put("email", email);
        body.put("password", password);
        body.put("confirmarPassword", confirmar);
        return body;
    }

    private HttpResponse<String> solicitarCodigo(Map<String, Object> body) throws Exception {
        return mutate(sesionAnonima(), "POST", "/api/registro/solicitar-codigo", body);
    }

    private HttpResponse<String> verificar(String email, String codigo) throws Exception {
        return mutate(sesionAnonima(), "POST", "/api/registro/verificar",
                Map.of("email", email, "codigo", codigo));
    }

    private String codigoIncorrecto(String correcto) {
        return correcto.equals("000000") ? "111111" : "000000";
    }

    @Test
    @DisplayName("Registro completo: código enviado, verificado, cuenta creada con rol usuario, BCrypt y login")
    void registroCompleto() throws Exception {
        String email = emailUnico("gmail.com");
        Map<String, Object> datosRegistro = solicitud("Ana Torres", email, PASSWORD, PASSWORD);

        HttpResponse<String> solicitud = solicitarCodigo(datosRegistro);
        assertEquals(202, solicitud.statusCode(), solicitud.body());
        assertFalse(solicitud.body().contains(emailService.ultimoCodigo(email)),
                "La respuesta nunca debe incluir el código");

        // La cuenta NO existe hasta verificar el código.
        assertTrue(usuarioRepository.findByEmail(email).isEmpty());

        String codigo = emailService.ultimoCodigo(email);
        assertNotNull(codigo, "Se debió enviar un código al correo");

        HttpResponse<String> verificacion = verificar(email, codigo);
        assertEquals(201, verificacion.statusCode(), verificacion.body());

        JsonNode body = json(verificacion);
        assertEquals(email, body.get("email").asText());
        assertEquals("CLIENTE", body.get("rol").asText());
        assertEquals(datosRegistro.get("dni"), body.get("dni").asText());
        assertEquals(datosRegistro.get("usuario"), body.get("usuario").asText());
        assertEquals("Ana", body.get("nombres").asText());
        assertEquals("Torres", body.get("apellidos").asText());
        assertEquals("ACTIVO", body.get("estado").asText());
        assertFalse(verificacion.body().contains("password"), "No debe exponer la contraseña");

        Usuario creado = usuarioRepository.findByEmail(email).orElseThrow();
        assertEquals("Ana Torres", creado.getNombre());
        assertEquals(datosRegistro.get("dni"), creado.getDni());
        assertEquals(datosRegistro.get("usuario"), creado.getUsuario());
        assertEquals("Ana", creado.getNombres());
        assertEquals("Torres", creado.getApellidos());
        assertEquals("CLIENTE", creado.getRol());
        assertNotEquals(PASSWORD, creado.getPassword(), "La contraseña no debe guardarse en texto plano");
        assertTrue(creado.getPassword().startsWith("$2"), "La contraseña debe guardarse con BCrypt");
        assertTrue(passwordEncoder.matches(PASSWORD, creado.getPassword()));

        // El login actual funciona con la cuenta nueva.
        Session session = login(email, PASSWORD);
        assertNotNull(session);

        // Y un usuario registrado no tiene permisos de admin.
        assertEquals(403, get(session, "/api/usuarios").statusCode());
    }

    @Test
    @DisplayName("Registro conserva nombre completo de 201 caracteres y permite login por correo")
    void nombreCompletoMaximoYLoginPorCorreo() throws Exception {
        String email = emailUnico("gmail.com");
        Map<String, Object> body = solicitud("Nombre Apellido", email, PASSWORD, PASSWORD);
        body.put("nombres", "N".repeat(100));
        body.put("apellidos", "A".repeat(100));

        HttpResponse<String> solicitar = solicitarCodigo(body);
        assertEquals(202, solicitar.statusCode(), solicitar.body());

        String codigo = emailService.ultimoCodigo(email);
        HttpResponse<String> verificar = verificar(email, codigo);
        assertEquals(201, verificar.statusCode(), verificar.body());

        Usuario creado = usuarioRepository.findByEmail(email).orElseThrow();
        assertEquals(201, creado.getNombre().length());
        assertEquals("N".repeat(100) + " " + "A".repeat(100), creado.getNombre());
        assertNotNull(login(email, PASSWORD));
    }

    @Test
    @DisplayName("Acepta cualquier proveedor válido (outlook, institucional, empresarial) y normaliza a minúsculas")
    void aceptaCualquierProveedor() throws Exception {
        for (String dominio : new String[] { "outlook.com", "universidad.edu.pe", "empresa.pe", "proton.me" }) {
            String email = emailUnico(dominio);
            HttpResponse<String> response = solicitarCodigo(
                    solicitud("Persona", email.toUpperCase(), PASSWORD, PASSWORD));
            assertEquals(202, response.statusCode(), dominio + ": " + response.body());
            assertNotNull(emailService.ultimoCodigo(email), "Debe enviarse al correo normalizado: " + dominio);
        }
    }

    @Test
    @DisplayName("Correo con formato inválido: rechazado, sin código enviado")
    void correoFormatoInvalido() throws Exception {
        String email = "persona@empresa";

        HttpResponse<String> response = solicitarCodigo(solicitud("Persona", email, PASSWORD, PASSWORD));

        assertTrue(response.statusCode() == 400 || response.statusCode() == 409, response.body());
        assertEquals(0, emailService.envios(email));
    }

    @Test
    @DisplayName("Un administrador no puede registrarse por el registro público (dominio reservado)")
    void adminNoPuedeRegistrarse() throws Exception {
        String email = "LuisRamos_Administrador@sportcourt.com.pe";

        HttpResponse<String> response = solicitarCodigo(solicitud("Luis Ramos", email, PASSWORD, PASSWORD));

        assertEquals(409, response.statusCode(), response.body());
        assertTrue(json(response).get("message").asText().contains("reservado para administradores"));
        assertEquals(0, emailService.envios(email.toLowerCase()));
        assertTrue(usuarioRepository.findByEmail(email).isEmpty());
        assertTrue(usuarioRepository.findByEmail(email.toLowerCase()).isEmpty());
    }

    @Test
    @DisplayName("Enviar rol=admin en el cuerpo no crea un administrador")
    void rolAdminEnElCuerpoSeIgnora() throws Exception {
        String email = emailUnico("hotmail.com");
        Map<String, Object> body = solicitud("Intento Admin", email, PASSWORD, PASSWORD);
        body.put("rol", "admin");
        body.put("estado", "INACTIVO");

        HttpResponse<String> response = solicitarCodigo(body);

        if (response.statusCode() == 202) {
            HttpResponse<String> verificacion = verificar(email, emailService.ultimoCodigo(email));
            assertEquals(201, verificacion.statusCode(), verificacion.body());
            Usuario creado = usuarioRepository.findByEmail(email).orElseThrow();
            assertEquals("CLIENTE", creado.getRol());
            assertEquals("ACTIVO", creado.getEstado());
        } else {
            // Si el servidor rechazara campos desconocidos, tampoco se crea nada.
            assertEquals(400, response.statusCode(), response.body());
            assertTrue(usuarioRepository.findByEmail(email).isEmpty());
        }
    }

    @Test
    @DisplayName("Correo ya registrado: 409 y no se envía código")
    void correoDuplicado() throws Exception {
        String email = emailUnico("gmail.com");
        crearUsuario(email, "OtraClave123", "usuario");

        HttpResponse<String> response = solicitarCodigo(solicitud("Duplicado", email, PASSWORD, PASSWORD));

        assertEquals(409, response.statusCode(), response.body());
        assertEquals(0, emailService.envios(email));
    }

    @Test
    @DisplayName("DNI duplicado: 409 y no se envía código")
    void dniDuplicado() throws Exception {
        Usuario existente = crearUsuario(uniqueEmail("dni-duplicado"), "OtraClave123", "usuario");
        Map<String, Object> body = solicitud("Persona Nueva", emailUnico("example.com"), PASSWORD, PASSWORD);
        body.put("dni", existente.getDni());

        HttpResponse<String> response = solicitarCodigo(body);

        assertEquals(409, response.statusCode(), response.body());
        assertTrue(json(response).get("message").asText().contains("DNI"));
        assertEquals(0, emailService.envios((String) body.get("email")));
    }

    @Test
    @DisplayName("Nombre de usuario duplicado: 409 y no se envía código")
    void usuarioDuplicado() throws Exception {
        Usuario existente = crearUsuario(uniqueEmail("usuario-duplicado"), "OtraClave123", "usuario");
        Map<String, Object> body = solicitud("Persona Nueva", emailUnico("example.com"), PASSWORD, PASSWORD);
        body.put("usuario", existente.getUsuario().toUpperCase());

        HttpResponse<String> response = solicitarCodigo(body);

        assertEquals(409, response.statusCode(), response.body());
        assertTrue(json(response).get("message").asText().contains("usuario"));
        assertEquals(0, emailService.envios((String) body.get("email")));
    }

    @Test
    @DisplayName("Contraseñas que no coinciden (409) o demasiado cortas (400)")
    void validacionDeContrasenas() throws Exception {
        String email = emailUnico("gmail.com");

        HttpResponse<String> distintas = solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD + "x"));
        assertEquals(409, distintas.statusCode(), distintas.body());
        assertTrue(json(distintas).get("message").asText().contains("no coinciden"));

        HttpResponse<String> corta = solicitarCodigo(solicitud("Ana", email, "corta", "corta"));
        assertEquals(400, corta.statusCode(), corta.body());

        assertEquals(0, emailService.envios(email));
    }

    @Test
    @DisplayName("Código incorrecto: 400 y no se crea la cuenta; luego el correcto sí la crea")
    void codigoIncorrecto() throws Exception {
        String email = emailUnico("yahoo.com");
        assertEquals(202, solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD)).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        HttpResponse<String> incorrecto = verificar(email, codigoIncorrecto(codigo));
        assertEquals(400, incorrecto.statusCode(), incorrecto.body());
        assertTrue(usuarioRepository.findByEmail(email).isEmpty());

        // El intento fallido quedó contado (no se revirtió con el error).
        CodigoVerificacion pendiente = codigoRepository
                .findFirstByEmailAndTipoAndUsadoFalseOrderByCreadoEnDescIdDesc(email, CodigoVerificacion.Tipo.REGISTRO)
                .orElseThrow();
        assertEquals(1, pendiente.getIntentos());

        assertEquals(201, verificar(email, codigo).statusCode());
    }

    @Test
    @DisplayName("Código expirado: 400 y no se crea la cuenta")
    void codigoExpirado() throws Exception {
        String email = emailUnico("icloud.com");
        assertEquals(202, solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD)).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        CodigoVerificacion pendiente = codigoRepository
                .findFirstByEmailAndTipoAndUsadoFalseOrderByCreadoEnDescIdDesc(email, CodigoVerificacion.Tipo.REGISTRO)
                .orElseThrow();
        pendiente.setExpiraEn(LocalDateTime.now().minusMinutes(1));
        codigoRepository.save(pendiente);

        HttpResponse<String> response = verificar(email, codigo);

        assertEquals(400, response.statusCode(), response.body());
        assertTrue(usuarioRepository.findByEmail(email).isEmpty());
    }

    @Test
    @DisplayName("Código de un solo uso: reutilizarlo falla")
    void codigoDeUnSoloUso() throws Exception {
        String email = emailUnico("gmail.com");
        assertEquals(202, solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD)).statusCode());
        String codigo = emailService.ultimoCodigo(email);

        assertEquals(201, verificar(email, codigo).statusCode());
        assertEquals(400, verificar(email, codigo).statusCode());
        assertEquals(1, usuarioRepository.findAll().stream().filter(u -> u.getEmail().equals(email)).count());
    }

    @Test
    @DisplayName("Pedir otro código de inmediato: 429")
    void reenvioInmediato() throws Exception {
        String email = emailUnico("gmail.com");
        assertEquals(202, solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD)).statusCode());

        HttpResponse<String> segundo = solicitarCodigo(solicitud("Ana", email, PASSWORD, PASSWORD));

        assertEquals(429, segundo.statusCode(), segundo.body());
        assertEquals(1, emailService.envios(email));
    }

    @Test
    @DisplayName("Sin token CSRF: 403")
    void sinCsrf() throws Exception {
        String email = emailUnico("gmail.com");

        HttpResponse<String> response = mutate(null, "POST", "/api/registro/solicitar-codigo",
                solicitud("Ana", email, PASSWORD, PASSWORD));

        assertEquals(403, response.statusCode());
        assertEquals(0, emailService.envios(email));
    }
}
