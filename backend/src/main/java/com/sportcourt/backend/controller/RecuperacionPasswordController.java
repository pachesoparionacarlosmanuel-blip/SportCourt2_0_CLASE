package com.sportcourt.backend.controller;

import com.sportcourt.backend.dto.RestablecerPasswordRequest;
import com.sportcourt.backend.dto.SolicitudRecuperacionRequest;
import com.sportcourt.backend.service.RecuperacionPasswordService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Recuperación de contraseña mediante código enviado al correo.
 * Endpoints públicos, pero protegidos con CSRF como el login.
 */
@RestController
@RequestMapping("/api/password")
@Tag(name = "Recuperación de contraseña", description = "Restablecer la contraseña con un código enviado al correo")
public class RecuperacionPasswordController {

    static final String MENSAJE_GENERICO =
            "Si el correo está registrado, recibirás un código de recuperación.";

    private final RecuperacionPasswordService recuperacionService;

    public RecuperacionPasswordController(RecuperacionPasswordService recuperacionService) {
        this.recuperacionService = recuperacionService;
    }

    /**
     * Siempre responde lo mismo, exista o no la cuenta.
     */
    @PostMapping("/solicitar-codigo")
    public ResponseEntity<Map<String, String>> solicitarCodigo(
            @Valid @RequestBody SolicitudRecuperacionRequest solicitud) {

        recuperacionService.solicitarCodigo(solicitud.getEmail());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("message", MENSAJE_GENERICO));
    }

    /**
     * Verifica el código y guarda la nueva contraseña (BCrypt).
     */
    @PostMapping("/restablecer")
    public ResponseEntity<Map<String, String>> restablecer(
            @Valid @RequestBody RestablecerPasswordRequest solicitud) {

        recuperacionService.restablecer(solicitud);

        return ResponseEntity.ok(Map.of(
                "message", "Tu contraseña se actualizó. Ya puedes iniciar sesión."));
    }
}
