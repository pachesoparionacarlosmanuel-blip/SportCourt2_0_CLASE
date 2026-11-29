package com.sportcourt.backend.dto;

/**
 * DTO de respuesta de login
 * No expone la contraseña al frontend
 */
public class LoginResponse {

    private Integer id;
    private String nombre;
    private String email;
    private String rol;
    private String usuario;
    private String dni;
    private String nombres;
    private String apellidos;
    private String estado;

    // Constructores
    public LoginResponse() {
    }

    public LoginResponse(Integer id, String nombre, String email, String rol) {
        this.id = id;
        this.nombre = nombre;
        this.email = email;
        this.rol = rol;
    }

    public LoginResponse(Integer id, String nombre, String email, String rol, String usuario,
            String dni, String nombres, String apellidos, String estado) {
        this(id, nombre, email, rol);
        this.usuario = usuario;
        this.dni = dni;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.estado = estado;
    }

    // Getters y Setters
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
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

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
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

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }
}
