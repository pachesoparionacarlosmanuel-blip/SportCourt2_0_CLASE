package com.sportcourt.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Paso 2 del registro público: correo + código recibido.
 */
public class VerificarRegistroRequest {

    @NotBlank(message = "El email es requerido")
    @Email(message = "El email no es válido")
    private String email;

    @NotBlank(message = "El código es requerido")
    @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "El código debe tener 6 dígitos")
    private String codigo;

    public VerificarRegistroRequest() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }
}
