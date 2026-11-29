package com.sportcourt.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

/**
 * DTO para Usuario con validaciones
 *
 * El DTO solo comprueba que el email tenga estructura de correo válida.
 * El formato permitido según el rol (cualquier correo válido fuera de
 * @sportcourt.com.pe para usuario, _Administrador@sportcourt.com.pe para
 * admin) es regla de negocio y se valida en UsuarioService.
 */
public class UsuarioDTO {

    private Integer id;

    @NotBlank(message = "El DNI es requerido")
    @jakarta.validation.constraints.Pattern(regexp = "^\\d{8}$", message = "El DNI debe tener ocho dígitos")
    private String dni;

    @NotBlank(message = "Los nombres son requeridos")
    @Size(max = 100, message = "Los nombres no pueden superar 100 caracteres")
    private String nombres;

    @NotBlank(message = "Los apellidos son requeridos")
    @Size(max = 100, message = "Los apellidos no pueden superar 100 caracteres")
    private String apellidos;

    @NotBlank(message = "El nombre de usuario es requerido")
    @Size(max = 50, message = "El nombre de usuario no puede superar 50 caracteres")
    private String usuario;

    @NotBlank(message = "El nombre es requerido")
    @Size(max = 201, message = "El nombre completo no puede superar 201 caracteres")
    private String nombre;

    @NotBlank(message = "El email es requerido")
    @Email(message = "El email no es válido")
    private String email;

    @NotBlank(message = "El rol es requerido")
    private String rol;

    @NotBlank(message = "El estado es requerido")
    private String estado;

    // Solo de entrada: se acepta al crear/modificar, nunca se serializa en
    // las respuestas de la API.
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    // Constructores
    public UsuarioDTO() {
    }

    public UsuarioDTO(Integer id, String nombre, String email, String rol) {
        this.id = id;
        this.nombre = nombre;
        this.email = email;
        this.rol = rol;
    }

    // Getters y Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getDni() {
        return dni;
    }

    public void setDni(String dni) {
        this.dni = dni;
    }

    public String getNombres() {
        return nombres;
    }

    public void setNombres(String nombres) {
        this.nombres = nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
