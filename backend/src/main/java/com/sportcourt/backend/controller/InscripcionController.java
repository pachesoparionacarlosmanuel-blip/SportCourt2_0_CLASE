package com.sportcourt.backend.controller;

import com.sportcourt.backend.dto.CambiarClaseInscripcionRequest;
import com.sportcourt.backend.dto.InscripcionDTO;
import com.sportcourt.backend.model.Inscripcion;
import com.sportcourt.backend.service.InscripcionService;
import com.sportcourt.backend.service.PagoService;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller para gestionar inscripciones
 * Utiliza InscripcionService para lógica de negocio con validaciones complejas
 */
@RestController
@RequestMapping("/api/inscripciones")
@Tag(name = "Inscripciones", description = "Inscripción de usuarios a clases y consulta de sus inscripciones")
public class InscripcionController {

    private final InscripcionService inscripcionService;
    private final PagoService pagoService;

    public InscripcionController(InscripcionService inscripcionService, PagoService pagoService) {
        this.inscripcionService = inscripcionService;
        this.pagoService = pagoService;
    }

    /**
     * Obtener todas las inscripciones
     */
    @GetMapping
    public ResponseEntity<List<InscripcionDTO>> listarInscripciones() {
        List<InscripcionDTO> inscripciones = inscripcionService.listarInscripcionesConNombreClase();
        return ResponseEntity.ok(inscripciones);
    }

    /**
     * Obtener una inscripción por ID
     */
    @GetMapping("/{id}")
public ResponseEntity<Inscripcion> buscarInscripcion(
        @PathVariable Integer id,
        org.springframework.security.core.Authentication authentication) {

    Inscripcion inscripcion = inscripcionService.obtenerInscripcion(id);

    Integer usuarioAutenticadoId =
            inscripcionService.obtenerUsuarioAutenticadoId();

    boolean esAdmin = authentication.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

    if (!esAdmin && !inscripcion.getUsuarioId().equals(usuarioAutenticadoId)) {
        throw new org.springframework.security.access.AccessDeniedException(
                "No tienes permiso para consultar esta inscripción");
    }

    return ResponseEntity.ok(inscripcion);
}

    /**
     * Crear una nueva inscripción
     * Validaciones: usuario existe, clase existe, no duplicada, cupos disponibles
     */
    @PostMapping
    public ResponseEntity<Inscripcion> crearInscripcion(@Valid @RequestBody InscripcionDTO inscripcionDTO) {
        Inscripcion inscripcionSaved = pagoService.crearInscripcionConPago(inscripcionDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(inscripcionSaved);
    }

    /**
     * Cambiar la clase de una inscripción existente.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Inscripcion> cambiarClaseInscripcion(
            @PathVariable Integer id,
            @Valid @RequestBody CambiarClaseInscripcionRequest request) {
        Inscripcion inscripcionSaved = pagoService.cambiarClaseInscripcion(id, request.getClaseId());
        return ResponseEntity.ok(inscripcionSaved);
    }

    /**
     * Cancelar una inscripción
     */
    @PutMapping("/{id}/cancelar")
    public ResponseEntity<Inscripcion> cancelarInscripcion(@PathVariable Integer id) {
        Inscripcion inscripcionSaved = pagoService.cancelarInscripcion(id);
        return ResponseEntity.ok(inscripcionSaved);
    }

    @PutMapping("/{id}/estado")
    public ResponseEntity<Inscripcion> cambiarEstado(
            @PathVariable Integer id,
            @RequestBody java.util.Map<String, String> body) {
        String estado = body == null ? null : body.get("estado");
        pagoService.cambiarEstadoInscripcionPorInscripcion(id, estado);
        return ResponseEntity.ok(inscripcionService.obtenerInscripcion(id));
    }

    /**
     * Eliminar una inscripción
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarInscripcion(@PathVariable Integer id) {
        inscripcionService.eliminarInscripcion(id);
        return ResponseEntity.noContent().build();
    }
}