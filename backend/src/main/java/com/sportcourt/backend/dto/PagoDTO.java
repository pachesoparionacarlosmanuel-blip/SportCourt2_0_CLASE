package com.sportcourt.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class PagoDTO {
    private Long id;
    private String codigo;
    private String tipoOperacion;
    private String estadoOperacion;
    private Integer reservaId;
    private Integer inscripcionId;
    private Integer usuarioId;
    private String cliente;
    private String email;
    private String concepto;
    private String profesor;
    private String horarioClase;
    private LocalDate fechaOperacion;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private BigDecimal importe;
    private String metodo;
    private String numeroOperacion;
    private LocalDateTime fechaPago;
    private String estado;
    private boolean comprobanteDisponible;
    private Integer validadoPor;
    private String administradorValidador;
    private LocalDateTime validadoEn;
    private String motivoRechazo;
    private LocalDateTime emitidoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getTipoOperacion() { return tipoOperacion; }
    public void setTipoOperacion(String tipoOperacion) { this.tipoOperacion = tipoOperacion; }
    public String getEstadoOperacion() { return estadoOperacion; }
    public void setEstadoOperacion(String estadoOperacion) { this.estadoOperacion = estadoOperacion; }
    public Integer getReservaId() { return reservaId; }
    public void setReservaId(Integer reservaId) { this.reservaId = reservaId; }
    public Integer getInscripcionId() { return inscripcionId; }
    public void setInscripcionId(Integer inscripcionId) { this.inscripcionId = inscripcionId; }
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getConcepto() { return concepto; }
    public void setConcepto(String concepto) { this.concepto = concepto; }
    public String getProfesor() { return profesor; }
    public void setProfesor(String profesor) { this.profesor = profesor; }
    public String getHorarioClase() { return horarioClase; }
    public void setHorarioClase(String horarioClase) { this.horarioClase = horarioClase; }
    public LocalDate getFechaOperacion() { return fechaOperacion; }
    public void setFechaOperacion(LocalDate fechaOperacion) { this.fechaOperacion = fechaOperacion; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }
    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }
    public BigDecimal getImporte() { return importe; }
    public void setImporte(BigDecimal importe) { this.importe = importe; }
    public String getMetodo() { return metodo; }
    public void setMetodo(String metodo) { this.metodo = metodo; }
    public String getNumeroOperacion() { return numeroOperacion; }
    public void setNumeroOperacion(String numeroOperacion) { this.numeroOperacion = numeroOperacion; }
    public LocalDateTime getFechaPago() { return fechaPago; }
    public void setFechaPago(LocalDateTime fechaPago) { this.fechaPago = fechaPago; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public boolean isComprobanteDisponible() { return comprobanteDisponible; }
    public void setComprobanteDisponible(boolean comprobanteDisponible) { this.comprobanteDisponible = comprobanteDisponible; }
    public Integer getValidadoPor() { return validadoPor; }
    public void setValidadoPor(Integer validadoPor) { this.validadoPor = validadoPor; }
    public String getAdministradorValidador() { return administradorValidador; }
    public void setAdministradorValidador(String administradorValidador) { this.administradorValidador = administradorValidador; }
    public LocalDateTime getValidadoEn() { return validadoEn; }
    public void setValidadoEn(LocalDateTime validadoEn) { this.validadoEn = validadoEn; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public void setMotivoRechazo(String motivoRechazo) { this.motivoRechazo = motivoRechazo; }
    public LocalDateTime getEmitidoEn() { return emitidoEn; }
    public void setEmitidoEn(LocalDateTime emitidoEn) { this.emitidoEn = emitidoEn; }
}
