package com.sportcourt.backend.controller;

import com.sportcourt.backend.service.CatalogoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/catalogos")
@Tag(name = "Catálogos", description = "Opciones públicas de canchas y clases")
public class CatalogoController {

    private final CatalogoService catalogoService;

    public CatalogoController(CatalogoService catalogoService) {
        this.catalogoService = catalogoService;
    }

    @GetMapping("/deportes")
    public ResponseEntity<List<String>> listarDeportes() {
        return ResponseEntity.ok(catalogoService.listarDeportes());
    }

    @GetMapping("/niveles-clase")
    public ResponseEntity<List<String>> listarNivelesClase() {
        return ResponseEntity.ok(catalogoService.listarNivelesClase());
    }
}
