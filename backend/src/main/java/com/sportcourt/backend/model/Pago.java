package com.sportcourt.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pago")
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true, length = 32)
    private String codigo;

    @Column(name = "reserva_id", unique = true)
    private Integer reservaId;

    @Column(name = "inscripcion_id", unique = true)
    private Integer inscripcionId;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Column(name = "importe", nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Column(name = "metodo", nullable = false, length = 20)
    private String metodo = "YAPE";

    @Column(name = "numero_operacion", unique = true, length = 80)
    private String numeroOperacion;

    @Column(name = "fecha_pago")
    private LocalDateTime fechaPago;

    @Column(name = "estado", nullable = false, length = 30)
    private String estado = "PENDIENTE";

    @Column(name = "comprobante_key", length = 80)
    private String comprobanteKey;

    @Column(name = "comprobante_tipo", length = 40)
    private String comprobanteTipo;

    @Column(name = "validado_por")
    private Integer validadoPor;

    @Column(name = "validado_en")
    private LocalDateTime validadoEn;

    @Column(name = "motivo_rechazo", length = 255)
    private String motivoRechazo;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @PrePersist
    void asegurarFechaCreacion() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Integer getReservaId() { return reservaId; }
    public void setReservaId(Integer reservaId) { this.reservaId = reservaId; }
    public Integer getInscripcionId() { return inscripcionId; }
    public void setInscripcionId(Integer inscripcionId) { this.inscripcionId = inscripcionId; }
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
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
    public String getComprobanteKey() { return comprobanteKey; }
    public void setComprobanteKey(String comprobanteKey) { this.comprobanteKey = comprobanteKey; }
    public String getComprobanteTipo() { return comprobanteTipo; }
    public void setComprobanteTipo(String comprobanteTipo) { this.comprobanteTipo = comprobanteTipo; }
    public Integer getValidadoPor() { return validadoPor; }
    public void setValidadoPor(Integer validadoPor) { this.validadoPor = validadoPor; }
    public LocalDateTime getValidadoEn() { return validadoEn; }
    public void setValidadoEn(LocalDateTime validadoEn) { this.validadoEn = validadoEn; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public void setMotivoRechazo(String motivoRechazo) { this.motivoRechazo = motivoRechazo; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
}
