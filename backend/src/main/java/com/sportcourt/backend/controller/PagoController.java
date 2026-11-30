package com.sportcourt.backend.controller;

import com.sportcourt.backend.dto.PagoDTO;
import com.sportcourt.backend.dto.RechazarPagoRequest;
import com.sportcourt.backend.service.PagoEvidenceStorage;
import com.sportcourt.backend.service.PagoService;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/pagos")
public class PagoController {
    private final PagoService pagoService;

    public PagoController(PagoService pagoService) {
        this.pagoService = pagoService;
    }

    @GetMapping("/configuracion")
    public PagoService.YapeConfig configuracion() {
        return pagoService.configuracionYape();
    }

    @GetMapping("/yape/qr")
    public ResponseEntity<ByteArrayResource> qrYape() {
        PagoService.YapeQr qr = pagoService.leerQr();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(qr.tipoContenido()))
                .body(new ByteArrayResource(qr.contenido()));
    }

    @GetMapping
    public List<PagoDTO> listar() {
        return pagoService.listar();
    }

    @GetMapping("/pendientes")
    public List<PagoDTO> pendientes() {
        return pagoService.listarPendientes();
    }

    @GetMapping("/reserva/{reservaId}")
    public PagoDTO porReserva(@PathVariable Integer reservaId) {
        return pagoService.obtenerPorReserva(reservaId);
    }

    @GetMapping("/inscripcion/{inscripcionId}")
    public PagoDTO porInscripcion(@PathVariable Integer inscripcionId) {
        return pagoService.obtenerPorInscripcion(inscripcionId);
    }

    @GetMapping("/{id}")
    public PagoDTO obtener(@PathVariable Long id) {
        return pagoService.obtener(id);
    }

    @PostMapping(value = "/{id}/evidencia", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PagoDTO subirEvidencia(
            @PathVariable Long id,
            @RequestParam String numeroOperacion,
            @RequestParam MultipartFile comprobante) {
        return pagoService.subirComprobante(id, numeroOperacion, comprobante);
    }

    @GetMapping("/{id}/comprobante")
    public ResponseEntity<ByteArrayResource> comprobante(@PathVariable Long id) {
        PagoEvidenceStorage.StoredEvidence file = pagoService.leerComprobante(id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"comprobante-pago\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(new ByteArrayResource(pagoService.leerArchivo(file.key())));
    }

    @PutMapping("/{id}/confirmar")
    public PagoDTO confirmar(@PathVariable Long id) {
        return pagoService.confirmar(id);
    }

    @PutMapping("/{id}/rechazar")
    public PagoDTO rechazar(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RechazarPagoRequest request) {
        return pagoService.rechazar(id, request == null ? null : request.getMotivo());
    }
}
