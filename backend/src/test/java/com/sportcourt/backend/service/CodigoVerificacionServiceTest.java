package com.sportcourt.backend.service;

import com.sportcourt.backend.exception.CodigoInvalidoException;
import com.sportcourt.backend.exception.TooManyRequestsException;
import com.sportcourt.backend.model.CodigoVerificacion;
import com.sportcourt.backend.model.CodigoVerificacion.Tipo;
import com.sportcourt.backend.repository.CodigoVerificacionRepository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests del ciclo de vida de los códigos de verificación contra H2 real
 * (sin mocks): generación, hash, expiración, un solo uso, intentos y
 * límites de envío.
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CodigoVerificacionServiceTest {

    @Autowired
    private CodigoVerificacionService codigoService;

    @Autowired
    private CodigoVerificacionRepository codigoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String emailUnico() {
        return "codigo-" + UUID.randomUUID() + "@test.com";
    }

    private CodigoVerificacion pendiente(String email, Tipo tipo) {
        return codigoRepository.findFirstByEmailAndTipoAndUsadoFalseOrderByCreadoEnDescIdDesc(email, tipo)
                .orElseThrow();
    }

    @Test
    @DisplayName("✅ Genera un código de 6 dígitos y guarda solo su hash BCrypt")
    void generaCodigoDeSeisDigitosHasheado() {
        String email = emailUnico();

        String codigo = codigoService.generar(email, Tipo.REGISTRO, "Ana", "$2a$10$hashDePrueba");

        assertTrue(codigo.matches("\\d{6}"), "El código debe tener 6 dígitos: " + codigo);

        CodigoVerificacion guardado = pendiente(email, Tipo.REGISTRO);
        assertNotEquals(codigo, guardado.getCodigoHash(), "El código no debe guardarse en claro");
        assertTrue(guardado.getCodigoHash().startsWith("$2"), "El código debe guardarse como hash BCrypt");
        assertTrue(passwordEncoder.matches(codigo, guardado.getCodigoHash()));
        assertFalse(guardado.isUsado());
        assertEquals(0, guardado.getIntentos());
        assertTrue(guardado.getExpiraEn().isAfter(LocalDateTime.now().plusMinutes(9)));
        assertTrue(guardado.getExpiraEn().isBefore(LocalDateTime.now().plusMinutes(11)));
    }

    @Test
    @DisplayName("✅ Código correcto: se verifica y queda marcado como usado")
    void codigoCorrecto() {
        String email = emailUnico();
        String codigo = codigoService.generar(email, Tipo.RECUPERACION, null, null);

        CodigoVerificacion consumido = codigoService.verificarYConsumir(email, Tipo.RECUPERACION, codigo);

        assertTrue(consumido.isUsado());
        assertTrue(codigoRepository.findById(consumido.getId()).orElseThrow().isUsado());
    }

    @Test
    @DisplayName("❌ Código incorrecto: se rechaza y suma un intento")
    void codigoIncorrecto() {
        String email = emailUnico();
        String codigo = codigoService.generar(email, Tipo.RECUPERACION, null, null);
        String incorrecto = codigo.equals("000000") ? "111111" : "000000";

        assertThrows(CodigoInvalidoException.class,
                () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, incorrecto));

        CodigoVerificacion guardado = pendiente(email, Tipo.RECUPERACION);
        assertEquals(1, guardado.getIntentos());
        assertFalse(guardado.isUsado());

        // El código correcto sigue sirviendo tras un intento fallido.
        assertDoesNotThrow(() -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, codigo));
    }

    @Test
    @DisplayName("❌ Código expirado: se rechaza aunque sea el correcto")
    void codigoExpirado() {
        String email = emailUnico();
        String codigo = codigoService.generar(email, Tipo.REGISTRO, "Ana", "$2a$10$hash");

        CodigoVerificacion guardado = pendiente(email, Tipo.REGISTRO);
        guardado.setExpiraEn(LocalDateTime.now().minusSeconds(1));
        codigoRepository.save(guardado);

        CodigoInvalidoException ex = assertThrows(CodigoInvalidoException.class,
                () -> codigoService.verificarYConsumir(email, Tipo.REGISTRO, codigo));
        assertTrue(ex.getMessage().contains("expirado"));
        assertTrue(codigoRepository.findById(guardado.getId()).orElseThrow().isUsado());
    }

    @Test
    @DisplayName("❌ Código de un solo uso: el segundo intento con el mismo código falla")
    void codigoDeUnSoloUso() {
        String email = emailUnico();
        String codigo = codigoService.generar(email, Tipo.RECUPERACION, null, null);

        codigoService.verificarYConsumir(email, Tipo.RECUPERACION, codigo);

        assertThrows(CodigoInvalidoException.class,
                () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, codigo));
    }

    @Test
    @DisplayName("❌ Tras 5 intentos fallidos el código se bloquea, incluso para el código correcto")
    void bloqueoPorIntentos() {
        String email = emailUnico();
        String codigo = codigoService.generar(email, Tipo.RECUPERACION, null, null);
        String incorrecto = codigo.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 4; i++) {
            assertThrows(CodigoInvalidoException.class,
                    () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, incorrecto));
        }
        CodigoInvalidoException quinto = assertThrows(CodigoInvalidoException.class,
                () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, incorrecto));
        assertTrue(quinto.getMessage().contains("Demasiados intentos"));

        assertThrows(CodigoInvalidoException.class,
                () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, codigo));
    }

    @Test
    @DisplayName("✅ Un código nuevo invalida el anterior")
    void codigoNuevoInvalidaElAnterior() {
        String email = emailUnico();
        String viejo = codigoService.generar(email, Tipo.RECUPERACION, null, null);

        // Se simula que ya pasó el tiempo mínimo de reenvío.
        CodigoVerificacion anterior = pendiente(email, Tipo.RECUPERACION);
        anterior.setCreadoEn(LocalDateTime.now().minusMinutes(2));
        codigoRepository.save(anterior);

        String nuevo = codigoService.generar(email, Tipo.RECUPERACION, null, null);

        if (!viejo.equals(nuevo)) {
            assertThrows(CodigoInvalidoException.class,
                    () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, viejo));
        }
        assertDoesNotThrow(() -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, nuevo));
    }

    @Test
    @DisplayName("❌ No se puede pedir otro código antes del tiempo mínimo de reenvío")
    void limiteDeReenvio() {
        String email = emailUnico();
        codigoService.generar(email, Tipo.REGISTRO, "Ana", "$2a$10$hash");

        TooManyRequestsException ex = assertThrows(TooManyRequestsException.class,
                () -> codigoService.generar(email, Tipo.REGISTRO, "Ana", "$2a$10$hash"));
        assertTrue(ex.getMessage().contains("segundos"));
    }

    @Test
    @DisplayName("❌ Máximo de envíos por hora")
    void limitePorHora() {
        String email = emailUnico();
        for (int i = 0; i < 5; i++) {
            CodigoVerificacion c = new CodigoVerificacion();
            c.setEmail(email);
            c.setTipo(Tipo.RECUPERACION);
            c.setCodigoHash("$2a$10$hash");
            c.setUsado(true);
            c.setCreadoEn(LocalDateTime.now().minusMinutes(50 - i));
            c.setExpiraEn(c.getCreadoEn().plusMinutes(10));
            codigoRepository.save(c);
        }

        TooManyRequestsException ex = assertThrows(TooManyRequestsException.class,
                () -> codigoService.generar(email, Tipo.RECUPERACION, null, null));
        assertTrue(ex.getMessage().contains("demasiados"));
    }

    @Test
    @DisplayName("✅ Registro y recuperación son independientes para el mismo correo")
    void tiposIndependientes() {
        String email = emailUnico();
        String registro = codigoService.generar(email, Tipo.REGISTRO, "Ana", "$2a$10$hash");
        String recuperacion = codigoService.generar(email, Tipo.RECUPERACION, null, null);

        if (!registro.equals(recuperacion)) {
            assertThrows(CodigoInvalidoException.class,
                    () -> codigoService.verificarYConsumir(email, Tipo.RECUPERACION, registro));
        }
        assertDoesNotThrow(() -> codigoService.verificarYConsumir(email, Tipo.REGISTRO, registro));
        assertEquals(List.of(), codigoRepository.findAll().stream()
                .filter(c -> c.getEmail().equals(email) && c.getTipo() == Tipo.REGISTRO && !c.isUsado())
                .toList());
    }
}
