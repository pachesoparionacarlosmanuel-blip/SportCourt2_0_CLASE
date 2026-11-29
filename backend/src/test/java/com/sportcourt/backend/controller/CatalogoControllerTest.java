package com.sportcourt.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportcourt.backend.model.CatalogoDeporte;
import com.sportcourt.backend.model.CatalogoNivelClase;
import com.sportcourt.backend.repository.CatalogoDeporteRepository;
import com.sportcourt.backend.repository.CatalogoNivelClaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CatalogoControllerTest extends AbstractControllerTest {

    @Autowired
    private CatalogoDeporteRepository deporteRepository;

    @Autowired
    private CatalogoNivelClaseRepository nivelRepository;

    @BeforeEach
    void seedCatalogos() {
        deporteRepository.findByValorIgnoreCase("Tenis").orElseGet(() -> {
            CatalogoDeporte deporte = new CatalogoDeporte();
            deporte.setValor("Tenis");
            return deporteRepository.save(deporte);
        });
        nivelRepository.findByValorIgnoreCase("Adultos").orElseGet(() -> {
            CatalogoNivelClase nivel = new CatalogoNivelClase();
            nivel.setValor("Adultos");
            return nivelRepository.save(nivel);
        });
    }

    @Test
    @DisplayName("GET /api/catalogos/deportes es público y devuelve valores seleccionables")
    void listarDeportesComoVisitante() throws Exception {
        HttpResponse<String> response = get(null, "/api/catalogos/deportes");

        assertEquals(200, response.statusCode());
        JsonNode body = json(response);
        assertTrue(body.isArray());
        assertTrue(contieneValor(body, "Tenis"));
    }

    @Test
    @DisplayName("GET /api/catalogos/niveles-clase es público y devuelve valores seleccionables")
    void listarNivelesComoVisitante() throws Exception {
        HttpResponse<String> response = get(null, "/api/catalogos/niveles-clase");

        assertEquals(200, response.statusCode());
        JsonNode body = json(response);
        assertTrue(body.isArray());
        assertTrue(contieneValor(body, "Adultos"));
    }

    private boolean contieneValor(JsonNode values, String expected) {
        for (JsonNode value : values) {
            if (expected.equals(value.asText())) {
                return true;
            }
        }
        return false;
    }
}
