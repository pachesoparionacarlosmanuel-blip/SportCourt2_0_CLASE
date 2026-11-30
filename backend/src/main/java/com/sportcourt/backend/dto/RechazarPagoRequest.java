package com.sportcourt.backend.dto;

import jakarta.validation.constraints.Size;

public class RechazarPagoRequest {
    @Size(max = 255, message = "El motivo no puede superar 255 caracteres")
    private String motivo;

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
}
