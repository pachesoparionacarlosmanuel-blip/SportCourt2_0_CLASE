package com.sportcourt.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportcourt.backend.model.Cancha;
import com.sportcourt.backend.model.Clase;
import com.sportcourt.backend.model.Pago;
import com.sportcourt.backend.service.PagoEvidenceStorage;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.repository.CanchaRepository;
import com.sportcourt.backend.repository.ClaseRepository;
import com.sportcourt.backend.repository.PagoRepository;
import com.sportcourt.backend.repository.ReservaRepository;
import com.sportcourt.backend.repository.InscripcionRepository;
import com.sportcourt.backend.service.PagoService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PagoControllerTest extends AbstractControllerTest {

    private static Path testQrPath;

    @TempDir
    Path tempDir;

    @DynamicPropertySource
    static void yapeProperties(DynamicPropertyRegistry registry) {
        try {
            testQrPath = Files.createTempFile("sportcourt-yape-qr-test-", ".png");
            Files.write(testQrPath, new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo preparar el QR temporal de prueba", ex);
        }
        registry.add("SPORTCOURT_YAPE_QR_PATH", () -> testQrPath.toString());
        registry.add("SPORTCOURT_YAPE_RECIPIENT", () -> "SportCourt Destinatario Prueba");
        registry.add("SPORTCOURT_YAPE_PHONE", () -> "TEST-PHONE-555-0100");
    }

    @AfterAll
    static void limpiarQrTemporal() throws IOException {
        if (testQrPath != null) {
            Files.deleteIfExists(testQrPath);
        }
    }

    @Autowired private CanchaRepository canchaRepository;
    @Autowired private ClaseRepository claseRepository;
    @Autowired private PagoRepository pagoRepository;
    @Autowired private ReservaRepository reservaRepository;
    @Autowired private InscripcionRepository inscripcionRepository;
    @Autowired private PagoEvidenceStorage evidenceStorage;

    private Cancha cancha() {
        Cancha cancha = new Cancha();
        cancha.setSport("Fútbol");
        cancha.setName("Cancha pago");
        cancha.setLocation("Zona A");
        cancha.setPrice(40.0);
        cancha.setStatus("disponible");
        cancha.setDescription("Prueba");
        return canchaRepository.save(cancha);
    }

    private Clase clase(int cupos) {
        Clase clase = new Clase();
        clase.setName("Clase pago");
        clase.setIcon("futbol");
        clase.setLevel("Adultos");
        clase.setSchedule("Lunes 18:00");
        clase.setProfessor("Prof. Test");
        clase.setPrice(125.50);
        clase.setSlots(cupos);
        return claseRepository.save(clase);
    }

    private Map<String, Object> reserva(Integer canchaId) {
        return Map.of(
                "canchaId", canchaId,
                "fecha", LocalDate.now().plusDays(3).toString(),
                "horaInicio", "10:00:00",
                "horaFin", "11:00:00");
    }

    private Map<String, Object> inscripcion(Integer claseId) {
        return Map.of("claseId", claseId, "fecha", LocalDate.now().toString());
    }

    private Map<String, Object> conUsuarioId(Map<String, Object> payload, Integer usuarioId) {
        Map<String, Object> request = new HashMap<>(payload);
        request.put("usuarioId", usuarioId);
        return request;
    }

    private HttpResponse<byte[]> getBytes(Session session, String path) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET();
        if (session != null) {
            request.header("Cookie", session.cookieHeader());
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private int crearReserva(Session session, Integer canchaId) throws Exception {
        HttpResponse<String> response = mutate(session, "POST", "/api/reservas", reserva(canchaId));
        assertEquals(201, response.statusCode(), response.body());
        return json(response).get("id").asInt();
    }

    @Test
    @DisplayName("El QR Yape privado se entrega a usuarios autenticados y valida configuración")
    void qrYapeProtegidoYValidado() throws Exception {
        assertNotEquals(200, get(null, "/api/pagos/yape/qr").statusCode());

        String customerEmail = uniqueEmail("qr-cliente");
        crearUsuario(customerEmail, "UserPass123", "usuario");
        Session customer = login(customerEmail, "UserPass123");
        JsonNode config = json(get(customer, "/api/pagos/configuracion"));
        assertEquals("SportCourt Destinatario Prueba", config.get("destinatario").asText());
        assertEquals("TEST-PHONE-555-0100", config.get("numero").asText());
        assertTrue(config.get("qrDisponible").asBoolean());
        assertEquals("", config.get("mensajeQr").asText());

        HttpResponse<byte[]> customerQr = getBytes(customer, "/api/pagos/yape/qr");
        assertEquals(200, customerQr.statusCode());
        assertEquals("image/png", customerQr.headers().firstValue("Content-Type").orElse(""));
        assertEquals(8, customerQr.body().length);

        String adminEmail = uniqueEmail("qr-admin");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session admin = login(adminEmail, "AdminPass123");
        assertEquals(200, getBytes(admin, "/api/pagos/yape/qr").statusCode());

        PagoService qrOnly = new PagoService(null, null, null, null, null, null, null, "", "SportCourt",
                testQrPath.toString());
        assertTrue(qrOnly.configuracionYape().qrDisponible());
        assertEquals("", qrOnly.configuracionYape().numero());

        PagoService phoneOnly = new PagoService(null, null, null, null, null, null, null, "TEST-PHONE-555-0199",
                "SportCourt", "");
        PagoService.YapeConfig phoneConfig = phoneOnly.configuracionYape();
        assertFalse(phoneConfig.qrDisponible());
        assertEquals("TEST-PHONE-555-0199", phoneConfig.numero());

        PagoService unconfigured = new PagoService(null, null, null, null, null, null, null, "", "", "");
        PagoService.YapeConfig missingConfig = unconfigured.configuracionYape();
        assertFalse(missingConfig.qrDisponible());
        assertTrue(missingConfig.mensajeQr().contains("no está configurado"));

        Path invalidQr = tempDir.resolve("qr-invalido.png");
        Files.write(invalidQr, "not-an-image".getBytes(StandardCharsets.UTF_8));
        PagoService invalid = new PagoService(null, null, null, null, null, null, null, "", "",
                invalidQr.toString());
        PagoService.YapeConfig invalidConfig = invalid.configuracionYape();
        assertFalse(invalidConfig.qrDisponible());
        assertTrue(invalidConfig.mensajeQr().contains("PNG o JPEG"));
    }

    @Test
    @DisplayName("Reserva crea pago Yape pendiente con importe tomado de MySQL")
    void reservaCreaPagoPersistido() throws Exception {
        String email = uniqueEmail("pago-reserva");
        var owner = crearUsuario(email, "UserPass123", "usuario");
        var otroUsuario = crearUsuario(uniqueEmail("pago-reserva-otro"), "OtherPass123", "usuario");
        Session session = login(email, "UserPass123");
        HttpResponse<String> created = mutate(session, "POST", "/api/reservas",
                conUsuarioId(reserva(cancha().getId()), otroUsuario.getId()));
        assertEquals(201, created.statusCode(), created.body());
        int reservaId = json(created).get("id").asInt();

        HttpResponse<String> response = get(session, "/api/pagos/reserva/" + reservaId);
        assertEquals(200, response.statusCode(), response.body());
        JsonNode payment = json(response);
        assertEquals("YAPE", payment.get("metodo").asText());
        assertEquals("PENDIENTE", payment.get("estado").asText());
        assertEquals(owner.getId(), payment.get("usuarioId").asInt());
        assertNotNull(payment.get("emitidoEn"));
        assertNotNull(pagoRepository.findByReservaId(reservaId).orElseThrow().getCreadoEn());
        assertEquals(0, payment.get("importe").decimalValue().compareTo(new BigDecimal("40.00")));
        assertTrue(pagoRepository.findByReservaId(reservaId).isPresent());

        Cancha tarifaInvalida = cancha();
        tarifaInvalida.setPrice(-10.0);
        canchaRepository.save(tarifaInvalida);
        long reservasAntes = reservaRepository.count();
        HttpResponse<String> rejected = mutate(session, "POST", "/api/reservas", reserva(tarifaInvalida.getId()));
        assertEquals(409, rejected.statusCode(), rejected.body());
        assertEquals(reservasAntes, reservaRepository.count());
    }

    @Test
    @DisplayName("Inscripción crea pago pendiente por el precio real de la clase")
    void inscripcionCreaPagoPersistido() throws Exception {
        String email = uniqueEmail("pago-clase");
        var owner = crearUsuario(email, "UserPass123", "usuario");
        var otroUsuario = crearUsuario(uniqueEmail("pago-clase-otro"), "OtherPass123", "usuario");
        Session session = login(email, "UserPass123");
        Clase claseValida = clase(2);
        HttpResponse<String> created = mutate(session, "POST", "/api/inscripciones",
                conUsuarioId(inscripcion(claseValida.getId()), otroUsuario.getId()));
        assertEquals(201, created.statusCode(), created.body());
        int id = json(created).get("id").asInt();

        JsonNode payment = json(get(session, "/api/pagos/inscripcion/" + id));
        assertEquals(owner.getId(), payment.get("usuarioId").asInt());
        assertEquals(0, payment.get("importe").decimalValue().compareTo(new BigDecimal("125.50")));
        assertEquals("PENDIENTE", payment.get("estado").asText());
        assertEquals("INSCRIPCION", payment.get("tipoOperacion").asText());

        Clase precioInvalido = clase(2);
        precioInvalido.setPrice(0.0);
        claseRepository.save(precioInvalido);
        long inscripcionesAntes = inscripcionRepository.count();
        HttpResponse<String> rejected = mutate(session, "POST", "/api/inscripciones",
                inscripcion(precioInvalido.getId()));
        assertEquals(409, rejected.statusCode(), rejected.body());
        assertEquals(inscripcionesAntes, inscripcionRepository.count());
    }

    @Test
    @DisplayName("La evidencia deja el pago pendiente de revisión; ADMIN confirma una sola vez")
    void evidenciaRequiereValidacionAdministrativa() throws Exception {
        String ownerEmail = uniqueEmail("pago-owner");
        crearUsuario(ownerEmail, "UserPass123", "usuario");
        Session owner = login(ownerEmail, "UserPass123");
        int reservaId = crearReserva(owner, cancha().getId());
        long paymentId = json(get(owner, "/api/pagos/reserva/" + reservaId)).get("id").asLong();

        String adminEmail = uniqueEmail("pago-admin");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session admin = login(adminEmail, "AdminPass123");
        HttpResponse<String> withoutEvidence = mutate(admin, "PUT", "/api/pagos/" + paymentId + "/confirmar", null);
        assertEquals(409, withoutEvidence.statusCode());
        assertEquals("PENDIENTE", json(get(owner, "/api/pagos/" + paymentId)).get("estado").asText());

        HttpResponse<String> invalidImage = uploadEvidence(owner, paymentId, "YAPE-OP-INVALID",
                "not-an-image".getBytes(StandardCharsets.UTF_8));
        assertEquals(409, invalidImage.statusCode());
        assertEquals("PENDIENTE", json(get(owner, "/api/pagos/" + paymentId)).get("estado").asText());
        MockMultipartFile oversized = new MockMultipartFile("comprobante", "large.png", "image/png",
                new byte[(int) PagoEvidenceStorage.MAX_BYTES + 1]);
        assertThrows(BusinessException.class, () -> evidenceStorage.store(oversized));

        HttpResponse<String> submitted = uploadEvidence(owner, paymentId, "YAPE-OP-123");
        assertEquals(200, submitted.statusCode(), submitted.body());
        assertEquals("PENDIENTE_VALIDACION", json(submitted).get("estado").asText());

        assertEquals(200, get(admin, "/api/pagos/pendientes").statusCode());
        HttpResponse<String> confirmed = mutate(admin, "PUT", "/api/pagos/" + paymentId + "/confirmar", null);
        assertEquals(200, confirmed.statusCode(), confirmed.body());
        assertEquals("PAGADO", json(confirmed).get("estado").asText());
        Pago stored = pagoRepository.findById(paymentId).orElseThrow();
        assertNotNull(stored.getValidadoPor());
        assertNotNull(stored.getValidadoEn());

        HttpResponse<String> duplicate = mutate(admin, "PUT", "/api/pagos/" + paymentId + "/confirmar", null);
        assertEquals(409, duplicate.statusCode());
    }

    @Test
    @DisplayName("Un cliente no puede leer evidencia de otro cliente")
    void evidenciaProtegidaPorPropietario() throws Exception {
        String ownerEmail = uniqueEmail("evidence-owner");
        crearUsuario(ownerEmail, "UserPass123", "usuario");
        Session owner = login(ownerEmail, "UserPass123");
        int reservaId = crearReserva(owner, cancha().getId());
        long paymentId = json(get(owner, "/api/pagos/reserva/" + reservaId)).get("id").asLong();
        assertEquals(200, uploadEvidence(owner, paymentId, "YAPE-OP-456").statusCode());
        assertEquals(403, get(owner, "/api/pagos/pendientes").statusCode());
        Pago payment = pagoRepository.findById(paymentId).orElseThrow();
        Path persistedFile = Path.of(System.getProperty("java.io.tmpdir"), "sportcourt-test-payment-evidence",
                payment.getComprobanteKey());
        assertTrue(Files.isRegularFile(persistedFile));

        String otherEmail = uniqueEmail("evidence-other");
        crearUsuario(otherEmail, "UserPass123", "usuario");
        Session other = login(otherEmail, "UserPass123");
        assertEquals(403, get(other, "/api/pagos/" + paymentId + "/comprobante").statusCode());
        assertEquals(403, get(other, "/api/pagos/" + paymentId).statusCode());

        String adminEmail = uniqueEmail("evidence-admin");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session admin = login(adminEmail, "AdminPass123");
        HttpResponse<String> adminEvidence = get(admin, "/api/pagos/" + paymentId + "/comprobante");
        assertEquals(200, adminEvidence.statusCode());
        assertEquals("image/png", adminEvidence.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    @DisplayName("Un pago rechazado se puede reenviar en la misma operación")
    void pagoRechazadoPuedeReenviarseSinDuplicarOperacion() throws Exception {
        String email = uniqueEmail("pago-reject");
        crearUsuario(email, "UserPass123", "usuario");
        Session owner = login(email, "UserPass123");
        Cancha cancha = cancha();
        int reservaId = crearReserva(owner, cancha.getId());
        long paymentId = json(get(owner, "/api/pagos/reserva/" + reservaId)).get("id").asLong();
        assertEquals(200, uploadEvidence(owner, paymentId, "YAPE-OP-789").statusCode());
        String adminEmail = uniqueEmail("pago-reject-admin");
        crearUsuario(adminEmail, "AdminPass123", "admin");
        Session admin = login(adminEmail, "AdminPass123");
        HttpResponse<String> rejected = mutate(admin, "PUT", "/api/pagos/" + paymentId + "/rechazar",
                Map.of("motivo", "Importe no coincide"));
        assertEquals(200, rejected.statusCode(), rejected.body());
        assertEquals("RECHAZADO", json(rejected).get("estado").asText());
        assertEquals("confirmada", reservaRepository.findById(reservaId).orElseThrow().getEstado());
        Pago pagoRechazado = pagoRepository.findById(paymentId).orElseThrow();
        assertEquals("Importe no coincide", pagoRechazado.getMotivoRechazo());
        String oldEvidenceKey = pagoRechazado.getComprobanteKey();

        HttpResponse<String> resubmitted = uploadEvidence(owner, paymentId, "YAPE-OP-790");
        assertEquals(200, resubmitted.statusCode(), resubmitted.body());
        assertEquals("PENDIENTE_VALIDACION", json(resubmitted).get("estado").asText());
        Pago pagoReenviado = pagoRepository.findById(paymentId).orElseThrow();
        assertEquals(reservaId, pagoReenviado.getReservaId());
        assertEquals("YAPE-OP-790", pagoReenviado.getNumeroOperacion());
        assertNull(pagoReenviado.getValidadoPor());
        assertNull(pagoReenviado.getValidadoEn());
        assertNull(pagoReenviado.getMotivoRechazo());
        assertFalse(Files.exists(Path.of(System.getProperty("java.io.tmpdir"),
                "sportcourt-test-payment-evidence", oldEvidenceKey)));

        HttpResponse<String> confirmed = mutate(admin, "PUT", "/api/pagos/" + paymentId + "/confirmar", null);
        assertEquals(200, confirmed.statusCode(), confirmed.body());
        assertEquals("PAGADO", json(confirmed).get("estado").asText());

        Clase clase = clase(2);
        HttpResponse<String> createdEnrollment = mutate(owner, "POST", "/api/inscripciones",
                inscripcion(clase.getId()));
        assertEquals(201, createdEnrollment.statusCode(), createdEnrollment.body());
        int inscripcionId = json(createdEnrollment).get("id").asInt();
        long paymentEnrollmentId = json(get(owner, "/api/pagos/inscripcion/" + inscripcionId))
                .get("id").asLong();
        assertEquals(200, uploadEvidence(owner, paymentEnrollmentId, "YAPE-INS-001").statusCode());
        HttpResponse<String> rejectedEnrollment = mutate(admin, "PUT",
                "/api/pagos/" + paymentEnrollmentId + "/rechazar", Map.of("motivo", "No coincide"));
        assertEquals(200, rejectedEnrollment.statusCode(), rejectedEnrollment.body());
        assertEquals("inscrita", inscripcionRepository.findById(inscripcionId).orElseThrow().getEstado());
        HttpResponse<String> resubmittedEnrollment = uploadEvidence(owner, paymentEnrollmentId, "YAPE-INS-002");
        assertEquals(200, resubmittedEnrollment.statusCode(), resubmittedEnrollment.body());
        assertEquals("PENDIENTE_VALIDACION", json(resubmittedEnrollment).get("estado").asText());
        assertEquals(inscripcionId, pagoRepository.findById(paymentEnrollmentId).orElseThrow().getInscripcionId());
    }

    private HttpResponse<String> uploadEvidence(Session session, long paymentId, String operation) throws Exception {
        return uploadEvidence(session, paymentId, operation,
                new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00});
    }

    private HttpResponse<String> uploadEvidence(Session session, long paymentId, String operation, byte[] image)
            throws Exception {
        String boundary = "SportCourtBoundary" + System.nanoTime();
        byte[] prefix = ("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"numeroOperacion\"\r\n\r\n"
                + operation + "\r\n--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"comprobante\"; filename=\"receipt.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] suffix = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[prefix.length + image.length + suffix.length];
        System.arraycopy(prefix, 0, body, 0, prefix.length);
        System.arraycopy(image, 0, body, prefix.length, image.length);
        System.arraycopy(suffix, 0, body, prefix.length + image.length, suffix.length);

        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/api/pagos/" + paymentId + "/evidencia"))
                .header("Cookie", session.cookieHeader())
                .header("X-XSRF-TOKEN", session.xsrfValue())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
