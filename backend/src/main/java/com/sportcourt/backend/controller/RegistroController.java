package com.sportcourt.backend.controller;

import com.sportcourt.backend.dto.SolicitudRegistroRequest;
import com.sportcourt.backend.dto.UsuarioDTO;
import com.sportcourt.backend.dto.VerificarRegistroRequest;
import com.sportcourt.backend.service.RegistroService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Registro público de usuarios con verificación de correo (rol "usuario").
 * Endpoints públicos, pero protegidos con CSRF como el login.
 */
@RestController
@RequestMapping("/api/registro")
@Tag(name = "Registro", description = "Registro público con verificación de correo")
public class RegistroController {

    private final RegistroService registroService;

    public RegistroController(RegistroService registroService) {
        this.registroService = registroService;
    }

    /**
     * Valida los datos y envía un código de verificación al correo.
     */
    @PostMapping("/solicitar-codigo")
    public ResponseEntity<Map<String, String>> solicitarCodigo(
            @Valid @RequestBody SolicitudRegistroRequest solicitud) {

        registroService.solicitarCodigo(solicitud);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "message", "Te enviamos un código de verificación a tu correo."));
    }

    /**
     * Verifica el código y crea la cuenta.
     */
    @PostMapping("/verificar")
    public ResponseEntity<UsuarioDTO> verificar(@Valid @RequestBody VerificarRegistroRequest solicitud) {

        UsuarioDTO creado = registroService.verificar(solicitud);

        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }
}
