package com.sportcourt.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportcourt.backend.model.Usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test de integración HTTP real (sin mocks) para /api/usuarios: solo ADMIN,
 * y nunca debe exponer la contraseña (SecurityConfig: hasRole("ADMIN") para
 * /api/usuarios/**).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UsuarioControllerTest extends AbstractControllerTest {

    @Test
    @DisplayName("GET /api/usuarios sin autenticar devuelve 403 (no hay AuthenticationEntryPoint configurado, no 401)")
    void listarUsuariosSinAutenticarDevuelve403() throws Exception {
        HttpResponse<String> response = get(null, "/api/usuarios");

        assertEquals(403, response.statusCode());
    }

    @Test
    @DisplayName("GET /api/usuarios como usuario sin rol ADMIN devuelve 403")
    void listarUsuariosComoUsuarioNoAdminDevuelve403() throws Exception {
        String email = uniqueEmail("usuarios-user");
        crearUsuario(email, "UserPass123", "usuario");
        Session session = login(email, "UserPass123");

        HttpResponse<String> response = get(session, "/api/usuarios");

        assertEquals(403, response.statusCode());
    }

    @Test
    @DisplayName("GET /api/usuarios como ADMIN devuelve la lista sin exponer contraseñas")
    void listarUsuariosComoAdmin() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin");
        Usuario admin = crearUsuario(adminEmail, "AdminPass123", "admin");
        crearUsuario(uniqueEmail("usuarios-otro"), "OtroPass123", "usuario");
        Session session = login(adminEmail, "AdminPass123");

        HttpResponse<String> response = get(session, "/api/usuarios");

        assertEquals(200, response.statusCode());
        assertFalse(response.body().contains("password") || response.body().contains("Password123")
                || response.body().toLowerCase().contains("adminpass"),
                "La respuesta jamás debe exponer contraseñas: " + response.body());

        JsonNode body = json(response);
        assertTrue(body.isArray());
        boolean contieneAdmin = false;
        for (JsonNode nodo : body) {
            assertFalse(nodo.has("password"), "El DTO de usuario no debe tener campo password");
            if (nodo.get("id").asInt() == admin.getId()) {
                contieneAdmin = true;
                assertEquals(adminEmail, nodo.get("email").asText());
                assertEquals("ADMIN", nodo.get("rol").asText());
            }
        }
        assertTrue(contieneAdmin);
    }

    @Test
    @DisplayName("GET /api/usuarios/{id} como ADMIN devuelve el usuario sin contraseña")
    void buscarUsuarioComoAdmin() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin-get");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session session = login(adminEmail, "AdminPass123");

        Usuario objetivo = crearUsuario(uniqueEmail("usuarios-objetivo"), "ObjPass123", "usuario");

        HttpResponse<String> response = get(session, "/api/usuarios/" + objetivo.getId());

        assertEquals(200, response.statusCode());
        JsonNode body = json(response);
        assertEquals(objetivo.getEmail(), body.get("email").asText());
        assertFalse(body.has("password"));
    }

    @Test
    @DisplayName("GET /api/usuarios/{id} inexistente como ADMIN devuelve 404")
    void buscarUsuarioInexistenteComoAdminDevuelve404() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin-404");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session session = login(adminEmail, "AdminPass123");

        HttpResponse<String> response = get(session, "/api/usuarios/999999");

        assertEquals(404, response.statusCode());
        JsonNode body = json(response);
        assertEquals("Not Found", body.get("error").asText());
    }

    @Test
    @DisplayName("GET /api/usuarios?q= busca por email y devuelve solo coincidencias")
    void buscarUsuariosComoAdmin() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin-search");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        String objetivoEmail = uniqueEmail("buscar-objetivo");
        Usuario objetivo = crearUsuario(objetivoEmail, "UserPass123", "usuario");
        crearUsuario(uniqueEmail("otro-usuario"), "UserPass123", "usuario");
        Session session = login(adminEmail, "AdminPass123");
        String termino = URLEncoder.encode("buscar-objetivo", StandardCharsets.UTF_8);

        HttpResponse<String> response = get(session, "/api/usuarios?q=" + termino);

        assertEquals(200, response.statusCode());
        JsonNode body = json(response);
        assertEquals(1, body.size());
        assertEquals(objetivo.getId(), body.get(0).get("id").asInt());
        assertEquals("ACTIVO", body.get(0).get("estado").asText());
    }

    @Test
    @DisplayName("POST y PUT /api/usuarios son rechazados para usuarios no administradores")
    void operacionesDeEscrituraRechazadasParaNoAdmin() throws Exception {
        String userEmail = uniqueEmail("usuarios-escritura-user");
        crearUsuario(userEmail, "UserPass123", "usuario");
        Session session = login(userEmail, "UserPass123");
        Map<String, Object> dto = Map.of(
                "dni", "12345678",
                "nombres", "Usuario",
                "apellidos", "Prueba",
                "usuario", "usuario-prueba",
                "nombre", "Usuario Prueba",
                "email", "usuario.prueba@example.com",
                "rol", "CLIENTE",
                "estado", "ACTIVO",
                "password", "UserPass123");

        HttpResponse<String> createResponse = mutate(session, "POST", "/api/usuarios", dto);
        HttpResponse<String> updateResponse = mutate(session, "PUT", "/api/usuarios/1", dto);

        assertEquals(403, createResponse.statusCode());
        assertEquals(403, updateResponse.statusCode());
    }

    @Test
    @DisplayName("ADMIN puede dar de baja y reactivar un usuario sin eliminarlo")
    void bajaLogicaYReactivacionComoAdmin() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin-estado");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Usuario objetivo = crearUsuario(uniqueEmail("usuarios-estado-objetivo"), "UserPass123", "usuario");
        Session session = login(adminEmail, "AdminPass123");

        HttpResponse<String> baja = mutate(session, "PUT", "/api/usuarios/" + objetivo.getId(),
                usuarioDto(objetivo, "INACTIVO"));
        assertEquals(200, baja.statusCode(), baja.body());
        assertEquals("INACTIVO", usuarioRepository.findById(objetivo.getId()).orElseThrow().getEstado());

        HttpResponse<String> reactivacion = mutate(session, "PUT", "/api/usuarios/" + objetivo.getId(),
                usuarioDto(objetivo, "ACTIVO"));
        assertEquals(200, reactivacion.statusCode(), reactivacion.body());
        assertEquals("ACTIVO", usuarioRepository.findById(objetivo.getId()).orElseThrow().getEstado());
    }

    @Test
    @DisplayName("No se puede dar de baja al último administrador activo")
    void noPermiteBajaDelUltimoAdministradorActivo() throws Exception {
        usuarioRepository.findAll().stream()
                .filter(usuario -> "ADMIN".equalsIgnoreCase(usuario.getRol()))
                .forEach(usuario -> {
                    usuario.setEstado("INACTIVO");
                    usuarioRepository.save(usuario);
                });
        String adminEmail = "CarlosPacheco_Administrador@sportcourt.com.pe";
        Usuario admin = crearUsuario(adminEmail, "AdminPass123", "admin");
        Session session = login(adminEmail, "AdminPass123");

        HttpResponse<String> response = mutate(session, "PUT", "/api/usuarios/" + admin.getId(),
                usuarioDto(admin, "INACTIVO"));

        assertEquals(409, response.statusCode());
        assertEquals("ACTIVO", usuarioRepository.findById(admin.getId()).orElseThrow().getEstado());
    }

    @Test
    @DisplayName("DELETE /api/usuarios/{id} no existe y no elimina físicamente usuarios")
    void noExisteEliminacionFisicaDeUsuarios() throws Exception {
        String adminEmail = uniqueEmail("usuarios-admin-no-delete");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Usuario objetivo = crearUsuario(uniqueEmail("usuarios-no-delete"), "UserPass123", "usuario");
        Session session = login(adminEmail, "AdminPass123");

        HttpResponse<String> response = mutate(session, "DELETE", "/api/usuarios/" + objetivo.getId(), null);

        assertEquals(405, response.statusCode());
        assertTrue(usuarioRepository.existsById(objetivo.getId()));
    }

    private Map<String, Object> usuarioDto(Usuario usuario, String estado) {
        return Map.of(
                "dni", usuario.getDni(),
                "nombres", usuario.getNombres(),
                "apellidos", usuario.getApellidos(),
                "usuario", usuario.getUsuario(),
                "nombre", usuario.getNombre(),
                "email", usuario.getEmail(),
                "rol", usuario.getRol(),
                "estado", estado);
    }
}
