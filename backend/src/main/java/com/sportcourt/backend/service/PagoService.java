package com.sportcourt.backend.service;

import com.sportcourt.backend.dto.InscripcionDTO;
import com.sportcourt.backend.dto.PagoDTO;
import com.sportcourt.backend.dto.ReservaDTO;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.ResourceNotFoundException;
import com.sportcourt.backend.model.Cancha;
import com.sportcourt.backend.model.Clase;
import com.sportcourt.backend.model.Inscripcion;
import com.sportcourt.backend.model.Pago;
import com.sportcourt.backend.model.Reserva;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.PagoRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional
public class PagoService {
    public static final String METODO_YAPE = "YAPE";
    public static final String PENDIENTE = "PENDIENTE";
    public static final String PENDIENTE_VALIDACION = "PENDIENTE_VALIDACION";
    public static final String PAGADO = "PAGADO";
    public static final String RECHAZADO = "RECHAZADO";
    public static final String CANCELADO = "CANCELADO";

    private final PagoRepository pagoRepository;
    private final ReservaService reservaService;
    private final InscripcionService inscripcionService;
    private final CanchaService canchaService;
    private final ClaseService claseService;
    private final UsuarioService usuarioService;
    private final PagoEvidenceStorage evidenceStorage;
    private final String yapePhone;
    private final String yapeRecipient;
    private final String yapeQrPath;

    public PagoService(
            PagoRepository pagoRepository,
            ReservaService reservaService,
            InscripcionService inscripcionService,
            CanchaService canchaService,
            ClaseService claseService,
            UsuarioService usuarioService,
            PagoEvidenceStorage evidenceStorage,
            @org.springframework.beans.factory.annotation.Value("${SPORTCOURT_YAPE_PHONE:${SPORTCOURT_YAPE_NUMBER:}}") String yapePhone,
            @org.springframework.beans.factory.annotation.Value("${SPORTCOURT_YAPE_RECIPIENT:}") String yapeRecipient,
            @org.springframework.beans.factory.annotation.Value("${SPORTCOURT_YAPE_QR_PATH:${SPORTCOURT_YAPE_QR_FILE:}}") String yapeQrPath) {
        this.pagoRepository = pagoRepository;
        this.reservaService = reservaService;
        this.inscripcionService = inscripcionService;
        this.canchaService = canchaService;
        this.claseService = claseService;
        this.usuarioService = usuarioService;
        this.evidenceStorage = evidenceStorage;
        this.yapePhone = yapePhone == null ? "" : yapePhone.trim();
        this.yapeRecipient = yapeRecipient == null ? "" : yapeRecipient.trim();
        this.yapeQrPath = yapeQrPath == null ? "" : yapeQrPath.trim();
    }

    public Reserva crearReservaConPago(ReservaDTO dto) {
        Reserva reserva = reservaService.crearReserva(dto);
        Cancha cancha = canchaService.obtenerCancha(reserva.getCanchaId());
        Pago pago = nuevoPago(reserva.getUsuarioId(), calcularImporteReserva(reserva, cancha));
        pago.setReservaId(reserva.getId());
        pagoRepository.save(pago);
        return reserva;
    }

    public Inscripcion crearInscripcionConPago(InscripcionDTO dto) {
        Inscripcion inscripcion = inscripcionService.crearInscripcion(dto);
        Clase clase = claseService.obtenerClase(inscripcion.getClaseId());
        Pago pago = nuevoPago(inscripcion.getUsuarioId(), calcularImporteClase(clase));
        pago.setInscripcionId(inscripcion.getId());
        pagoRepository.save(pago);
        return inscripcion;
    }

    public Reserva actualizarReserva(Integer id, ReservaDTO dto) {
        Pago pago = pagoRepository.findByReservaId(id).orElse(null);
        exigirPagoEditable(pago);
        Reserva reserva = reservaService.actualizarReserva(id, dto);
        if (pago != null) {
            Cancha cancha = canchaService.obtenerCancha(reserva.getCanchaId());
            pago.setImporte(calcularImporteReserva(reserva, cancha));
            pagoRepository.save(pago);
        }
        return reserva;
    }

    public Inscripcion cambiarClaseInscripcion(Integer id, Integer nuevaClaseId) {
        Pago pago = pagoRepository.findByInscripcionId(id).orElse(null);
        exigirPagoEditable(pago);
        Inscripcion inscripcion = inscripcionService.cambiarClaseInscripcion(id, nuevaClaseId);
        if (pago != null) {
            pago.setImporte(calcularImporteClase(claseService.obtenerClase(nuevaClaseId)));
            pagoRepository.save(pago);
        }
        return inscripcion;
    }

    private Pago nuevoPago(Integer usuarioId, BigDecimal importe) {
        Pago pago = new Pago();
        pago.setCodigo("SC-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT));
        pago.setUsuarioId(usuarioId);
        pago.setImporte(validarImporte(importe));
        pago.setMetodo(METODO_YAPE);
        pago.setEstado(PENDIENTE);
        pago.setCreadoEn(LocalDateTime.now());
        return pago;
    }

    private BigDecimal calcularImporteReserva(Reserva reserva, Cancha cancha) {
        long segundos = Duration.between(reserva.getHoraInicio(), reserva.getHoraFin()).getSeconds();
        if (segundos <= 0) {
            throw new BusinessException("La duración de la reserva debe ser positiva");
        }
        BigDecimal importe = precioPositivo(cancha.getPrice(), "La tarifa de la cancha")
                .multiply(BigDecimal.valueOf(segundos))
                .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);
        return validarImporte(importe);
    }

    private BigDecimal calcularImporteClase(Clase clase) {
        return validarImporte(precioPositivo(clase.getPrice(), "El precio de la clase")
                .setScale(2, RoundingMode.HALF_UP));
    }

    private BigDecimal precioPositivo(double precio, String concepto) {
        if (!Double.isFinite(precio) || precio <= 0) {
            throw new BusinessException(concepto + " debe ser mayor que cero");
        }
        return BigDecimal.valueOf(precio);
    }

    private BigDecimal validarImporte(BigDecimal importe) {
        if (importe == null || importe.signum() <= 0) {
            throw new BusinessException("El importe del pago debe ser mayor que cero");
        }
        return importe.setScale(2, RoundingMode.HALF_UP);
    }

    public PagoDTO obtenerPorReserva(Integer reservaId) {
        Pago pago = pagoRepository.findByReservaId(reservaId)
                .orElseThrow(() -> new ResourceNotFoundException("Pago de la reserva no encontrado"));
        verificarPropietario(pago);
        return aDTO(pago);
    }

    public PagoDTO obtenerPorInscripcion(Integer inscripcionId) {
        Pago pago = pagoRepository.findByInscripcionId(inscripcionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pago de la inscripción no encontrado"));
        verificarPropietario(pago);
        return aDTO(pago);
    }

    public PagoDTO obtener(Long id) {
        return aDTO(obtenerPagoAutorizado(id));
    }

    public List<PagoDTO> listar() {
        List<Pago> pagos = esAdmin()
                ? pagoRepository.findAllByOrderByCreadoEnDesc()
                : pagoRepository.findByUsuarioIdOrderByCreadoEnDesc(usuarioActual().getId());
        return pagos.stream().map(this::aDTO).toList();
    }

    public List<PagoDTO> listarPendientes() {
        exigirAdmin();
        return pagoRepository.findByEstadoOrderByCreadoEnAsc(PENDIENTE_VALIDACION)
                .stream().map(this::aDTO).toList();
    }

    public PagoDTO subirComprobante(Long id, String numeroOperacion, MultipartFile file) {
        Pago pago = pagoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        verificarPropietario(pago);
        boolean esReenvio = RECHAZADO.equals(pago.getEstado());
        if (!PENDIENTE.equals(pago.getEstado()) && !esReenvio) {
            throw new BusinessException("Este pago ya fue validado o cancelado");
        }
        if (esReenvio) {
            validarOperacionActiva(pago);
        }
        String numero = numeroOperacion == null ? "" : numeroOperacion.trim();
        if (numero.isBlank() || numero.length() > 80) {
            throw new BusinessException("Ingresa un número de operación válido (máximo 80 caracteres)");
        }
        if (pagoRepository.existsByNumeroOperacion(numero)
                && !numero.equals(pago.getNumeroOperacion())) {
            throw new BusinessException("Ese número de operación ya fue registrado");
        }

        String evidenciaAnterior = esReenvio ? pago.getComprobanteKey() : null;
        PagoEvidenceStorage.StoredEvidence stored = evidenceStorage.store(file);
        try {
            pago.setComprobanteKey(stored.key());
            pago.setComprobanteTipo(stored.contentType());
            pago.setNumeroOperacion(numero);
            pago.setFechaPago(LocalDateTime.now());
            pago.setEstado(PENDIENTE_VALIDACION);
            pago.setValidadoPor(null);
            pago.setValidadoEn(null);
            pago.setMotivoRechazo(null);
            pagoRepository.save(pago);
            PagoDTO dto = aDTO(pago);
            if (evidenciaAnterior != null && !evidenciaAnterior.equals(stored.key())) {
                eliminarEvidenciaDespuesDeConfirmar(evidenciaAnterior);
            }
            return dto;
        } catch (RuntimeException ex) {
            evidenceStorage.delete(stored.key());
            throw ex;
        }
    }

    public PagoEvidenceStorage.StoredEvidence leerComprobante(Long id) {
        Pago pago = obtenerPagoAutorizado(id);
        if (pago.getComprobanteKey() == null) {
            throw new ResourceNotFoundException("Este pago todavía no tiene imagen de comprobante");
        }
        return new PagoEvidenceStorage.StoredEvidence(pago.getComprobanteKey(), pago.getComprobanteTipo());
    }

    public byte[] leerArchivo(String key) {
        return evidenceStorage.read(key);
    }

    public YapeQr leerQr() {
        if (yapeQrPath.isBlank()) {
            throw new ResourceNotFoundException("El QR oficial de Yape todavía no está configurado");
        }
        Path qrPath;
        try {
            qrPath = Path.of(yapeQrPath).toAbsolutePath().normalize();
        } catch (InvalidPathException ex) {
            throw new BusinessException("La ruta configurada para el QR no es válida");
        }
        if (!Files.isRegularFile(qrPath) || !Files.isReadable(qrPath)) {
            throw new ResourceNotFoundException("El QR configurado no existe o no está disponible para lectura");
        }
        try {
            if (Files.size(qrPath) > 5L * 1024 * 1024) {
                throw new BusinessException("El archivo QR excede 5 MB");
            }
            byte[] data = Files.readAllBytes(qrPath);
            if (data.length > 5L * 1024 * 1024) {
                throw new BusinessException("El archivo QR excede 5 MB");
            }
            String type = imageType(data);
            if (type == null) {
                throw new BusinessException("El archivo QR debe ser PNG o JPEG");
            }
            return new YapeQr(data, type);
        } catch (IOException ex) {
            throw new com.sportcourt.backend.exception.ServicioPagoException("No se pudo leer el QR configurado.", ex);
        }
    }

    public YapeConfig configuracionYape() {
        boolean qrAvailable;
        String qrMessage;
        try {
            leerQr();
            qrAvailable = true;
            qrMessage = "";
        } catch (ResourceNotFoundException | BusinessException ex) {
            qrAvailable = false;
            qrMessage = ex.getMessage();
        }
        return new YapeConfig("YAPE", yapePhone, yapeRecipient, qrAvailable, qrMessage,
                "Transfiere el importe exacto por Yape, guarda el número de operación y adjunta la captura. "
                        + "Verifica en tu aplicación Yape que el destinatario coincida antes de transferir. "
                        + "El administrador revisará manualmente el pago; enviar la imagen no confirma el pago.");
    }

    public PagoDTO confirmar(Long id) {
        exigirAdmin();
        Pago pago = pagoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        exigirPendienteValidacion(pago);
        if (pago.getComprobanteKey() == null || pago.getNumeroOperacion() == null) {
            throw new BusinessException("No se puede confirmar un pago sin número e imagen de operación");
        }
        pago.setEstado(PAGADO);
        pago.setValidadoPor(usuarioActual().getId());
        pago.setValidadoEn(LocalDateTime.now());
        pago.setMotivoRechazo(null);
        return aDTO(pagoRepository.save(pago));
    }

    public PagoDTO rechazar(Long id, String motivo) {
        exigirAdmin();
        Pago pago = pagoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        exigirPendienteValidacion(pago);
        pago.setEstado(RECHAZADO);
        pago.setValidadoPor(usuarioActual().getId());
        pago.setValidadoEn(LocalDateTime.now());
        pago.setMotivoRechazo(motivo == null || motivo.isBlank() ? "Comprobante rechazado por administración" : motivo.trim());
        return aDTO(pagoRepository.save(pago));
    }

    public Reserva cancelarReserva(Integer id) {
        Reserva reserva = reservaService.cancelarReserva(id);
        pagoRepository.findByReservaId(id).ifPresent(this::cancelarPendiente);
        return reserva;
    }

    public Inscripcion cancelarInscripcion(Integer id) {
        Inscripcion inscripcion = inscripcionService.cancelarInscripcion(id);
        pagoRepository.findByInscripcionId(id).ifPresent(this::cancelarPendiente);
        return inscripcion;
    }

    public String cambiarEstadoReserva(Long pagoId, String estado) {
        exigirAdmin();
        Pago pago = pagoRepository.findById(pagoId)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        if (pago.getReservaId() == null) throw new BusinessException("El pago no corresponde a una reserva");
        String nuevo = estado == null ? "" : estado.trim().toLowerCase(Locale.ROOT);
        if (!List.of("confirmada", "cancelada", "completada").contains(nuevo)) {
            throw new BusinessException("Estado de reserva no válido");
        }
        if ("completada".equals(nuevo) && !PAGADO.equals(pago.getEstado())) {
            throw new BusinessException("Solo se puede completar una reserva con pago validado");
        }
        return reservaService.cambiarEstadoAdministrativo(pago.getReservaId(), nuevo).getEstado();
    }

    public String cambiarEstadoInscripcion(Long pagoId, String estado) {
        exigirAdmin();
        Pago pago = pagoRepository.findById(pagoId)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        if (pago.getInscripcionId() == null) throw new BusinessException("El pago no corresponde a una inscripción");
        String nuevo = estado == null ? "" : estado.trim().toLowerCase(Locale.ROOT);
        if (!List.of("inscrita", "cancelada", "finalizada").contains(nuevo)) {
            throw new BusinessException("Estado de inscripción no válido");
        }
        if ("finalizada".equals(nuevo) && !PAGADO.equals(pago.getEstado())) {
            throw new BusinessException("Solo se puede finalizar una inscripción con pago validado");
        }
        return inscripcionService.cambiarEstadoAdministrativo(pago.getInscripcionId(), nuevo).getEstado();
    }

    public void cambiarEstadoReservaPorReserva(Integer reservaId, String estado) {
        exigirAdmin();
        String nuevo = estado == null ? "" : estado.trim().toLowerCase(Locale.ROOT);
        if (!List.of("confirmada", "cancelada", "completada").contains(nuevo)) {
            throw new BusinessException("Estado de reserva no válido");
        }
        Pago pago = pagoRepository.findByReservaId(reservaId).orElse(null);
        if ("completada".equals(nuevo) && (pago == null || !PAGADO.equals(pago.getEstado()))) {
            throw new BusinessException("Solo se puede completar una reserva con pago validado");
        }
        if ("confirmada".equals(nuevo) && pago != null && !PAGADO.equals(pago.getEstado())) {
            throw new BusinessException("Solo se puede reactivar una reserva con pago validado");
        }
        reservaService.cambiarEstadoAdministrativo(reservaId, nuevo);
        if ("cancelada".equals(nuevo) && pago != null) cancelarPendiente(pago);
    }

    public void cambiarEstadoInscripcionPorInscripcion(Integer inscripcionId, String estado) {
        exigirAdmin();
        String nuevo = estado == null ? "" : estado.trim().toLowerCase(Locale.ROOT);
        if (!List.of("inscrita", "cancelada", "finalizada").contains(nuevo)) {
            throw new BusinessException("Estado de inscripción no válido");
        }
        Pago pago = pagoRepository.findByInscripcionId(inscripcionId).orElse(null);
        if ("finalizada".equals(nuevo) && (pago == null || !PAGADO.equals(pago.getEstado()))) {
            throw new BusinessException("Solo se puede finalizar una inscripción con pago validado");
        }
        if ("inscrita".equals(nuevo) && pago != null && !PAGADO.equals(pago.getEstado())) {
            throw new BusinessException("Solo se puede reactivar una inscripción con pago validado");
        }
        inscripcionService.cambiarEstadoAdministrativo(inscripcionId, nuevo);
        if ("cancelada".equals(nuevo) && pago != null) cancelarPendiente(pago);
    }

    private void cancelarPendiente(Pago pago) {
        if (PENDIENTE.equals(pago.getEstado()) || PENDIENTE_VALIDACION.equals(pago.getEstado())) {
            pago.setEstado(CANCELADO);
            pagoRepository.save(pago);
        }
    }

    private void exigirPagoEditable(Pago pago) {
        if (pago != null && (!PENDIENTE.equals(pago.getEstado()) || pago.getComprobanteKey() != null)) {
            throw new BusinessException("No se puede modificar la operación después de enviar el comprobante de pago");
        }
    }

    private void exigirPendienteValidacion(Pago pago) {
        if (!PENDIENTE_VALIDACION.equals(pago.getEstado())) {
            throw new BusinessException("El pago no está pendiente de validación o ya fue procesado");
        }
    }

    private void validarOperacionActiva(Pago pago) {
        if (pago.getReservaId() != null) {
            if (!"confirmada".equalsIgnoreCase(reservaService.obtenerReserva(pago.getReservaId()).getEstado())) {
                throw new BusinessException("La reserva ya no está activa y no admite otro comprobante");
            }
            return;
        }
        if (pago.getInscripcionId() != null
                && !"inscrita".equalsIgnoreCase(inscripcionService.obtenerInscripcion(pago.getInscripcionId()).getEstado())) {
            throw new BusinessException("La inscripción ya no está activa y no admite otro comprobante");
        }
    }

    private void eliminarEvidenciaDespuesDeConfirmar(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    evidenceStorage.delete(key);
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger(PagoService.class)
                            .error("No se pudo eliminar la evidencia anterior de un pago reenviado.", ex);
                }
            }
        });
    }

    private Pago obtenerPagoAutorizado(Long id) {
        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado"));
        verificarPropietario(pago);
        return pago;
    }

    private void verificarPropietario(Pago pago) {
        if (!esAdmin() && !pago.getUsuarioId().equals(usuarioActual().getId())) {
            throw new AccessDeniedException("No tienes permiso para consultar este pago");
        }
    }

    private Usuario usuarioActual() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Debes iniciar sesión");
        }
        return usuarioService.obtenerUsuarioPorEmail(authentication.getName());
    }

    private boolean esAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private void exigirAdmin() {
        if (!esAdmin()) throw new AccessDeniedException("Solo ADMIN puede validar pagos o cambiar estados");
    }

    private PagoDTO aDTO(Pago pago) {
        Usuario usuario = usuarioService.obtenerUsuario(pago.getUsuarioId());
        PagoDTO dto = new PagoDTO();
        dto.setId(pago.getId());
        dto.setCodigo(pago.getCodigo());
        dto.setTipoOperacion(pago.getReservaId() != null ? "RESERVA" : "INSCRIPCION");
        dto.setReservaId(pago.getReservaId());
        dto.setInscripcionId(pago.getInscripcionId());
        dto.setUsuarioId(pago.getUsuarioId());
        dto.setCliente(usuario.getNombre());
        dto.setEmail(usuario.getEmail());
        dto.setImporte(pago.getImporte());
        dto.setMetodo(pago.getMetodo());
        dto.setNumeroOperacion(pago.getNumeroOperacion());
        dto.setFechaPago(pago.getFechaPago());
        dto.setEstado(pago.getEstado());
        dto.setComprobanteDisponible(pago.getComprobanteKey() != null);
        dto.setValidadoPor(pago.getValidadoPor());
        dto.setValidadoEn(pago.getValidadoEn());
        dto.setMotivoRechazo(pago.getMotivoRechazo());
        dto.setEmitidoEn(pago.getCreadoEn());
        if (pago.getValidadoPor() != null) {
            dto.setAdministradorValidador(usuarioService.obtenerUsuario(pago.getValidadoPor()).getNombre());
        }
        if (pago.getReservaId() != null) {
            Reserva reserva = reservaService.obtenerReserva(pago.getReservaId());
            Cancha cancha = canchaService.obtenerCancha(reserva.getCanchaId());
            dto.setConcepto(cancha.getName());
            dto.setEstadoOperacion(reserva.getEstado());
            dto.setFechaOperacion(reserva.getFecha());
            dto.setHoraInicio(reserva.getHoraInicio());
            dto.setHoraFin(reserva.getHoraFin());
        } else if (pago.getInscripcionId() != null) {
            Inscripcion inscripcion = inscripcionService.obtenerInscripcion(pago.getInscripcionId());
            Clase clase = claseService.obtenerClase(inscripcion.getClaseId());
            dto.setConcepto(clase.getName());
            dto.setEstadoOperacion(inscripcion.getEstado());
            dto.setProfesor(clase.getProfessor());
            dto.setHorarioClase(clase.getSchedule());
            dto.setFechaOperacion(inscripcion.getFecha());
        }
        return dto;
    }

    private String imageType(byte[] data) {
        if (data.length >= 8 && data[0] == (byte) 0x89 && data[1] == 0x50
                && data[2] == 0x4e && data[3] == 0x47) return "image/png";
        if (data.length >= 3 && data[0] == (byte) 0xff && data[1] == (byte) 0xd8
                && data[2] == (byte) 0xff) return "image/jpeg";
        return null;
    }

    public record YapeConfig(
            String metodo,
            String numero,
            String destinatario,
            boolean qrDisponible,
            String mensajeQr,
            String instrucciones) { }

    public record YapeQr(byte[] contenido, String tipoContenido) { }
}
