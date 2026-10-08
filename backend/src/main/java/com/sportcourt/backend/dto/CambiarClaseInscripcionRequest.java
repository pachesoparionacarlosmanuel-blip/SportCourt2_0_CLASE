package com.sportcourt.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class CambiarClaseInscripcionRequest {

    @NotNull(message = "El ID de la clase es requerido")
    @Positive(message = "El ID de la clase debe ser un número positivo")
    private Integer claseId;

    public Integer getClaseId() {
        return claseId;
    }

    public void setClaseId(Integer claseId) {
        this.claseId = claseId;
    }
}
