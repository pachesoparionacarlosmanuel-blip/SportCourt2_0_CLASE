package com.sportcourt.backend.service;

import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.CodigoInvalidoException;
import com.sportcourt.backend.exception.TooManyRequestsException;
import com.sportcourt.backend.model.CodigoVerificacion;
import com.sportcourt.backend.repository.CodigoVerificacionRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Genera y verifica los códigos temporales enviados por correo.
 *
 * - 6 dígitos generados con SecureRandom.
 * - Se guarda solo el hash BCrypt del código.
 * - Expira a los N minutos y es de un solo uso.
 * - Se bloquea tras N intentos fallidos.
 * - Al emitir uno nuevo se invalidan los anteriores.
 * - Límite de reenvío (segundos entre envíos y máximo por hora).
 *
 * No hace rollback con BusinessException: un intento fallido debe quedar
 * contado aunque la petición termine en error. Tampoco con
 * TooManyRequestsException, que se lanza antes de escribir nada y que la
 * recuperación de contraseña captura (si marcara la transacción como
 * rollback-only, el commit de quien la captura fallaría).
 */
@Service
@Transactional(noRollbackFor = { BusinessException.class, TooManyRequestsException.class })
public class CodigoVerificacionService {

    static final String MENSAJE_CODIGO_INVALIDO =
            "El código es incorrecto o ha expirado. Solicita uno nuevo si es necesario.";

    private final CodigoVerificacionRepository codigoRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    private final int expiracionMinutos;
    private final int maxIntentos;
    private final int reenvioSegundos;
    private final int maxEnviosPorHora;

    public CodigoVerificacionService(
            CodigoVerificacionRepository codigoRepository,
            PasswordEncoder passwordEncoder,
            @Value("${sportcourt.codigo.expiracion-minutos:10}") int expiracionMinutos,
            @Value("${sportcourt.codigo.max-intentos:5}") int maxIntentos,
            @Value("${sportcourt.codigo.reenvio-segundos:60}") int reenvioSegundos,
            @Value("${sportcourt.codigo.max-envios-por-hora:5}") int maxEnviosPorHora) {
        this.codigoRepository = codigoRepository;
        this.passwordEncoder = passwordEncoder;
        this.expiracionMinutos = expiracionMinutos;
        this.maxIntentos = maxIntentos;
        this.reenvioSegundos = reenvioSegundos;
        this.maxEnviosPorHora = maxEnviosPorHora;
    }

    public int getExpiracionMinutos() {
        return expiracionMinutos;
    }

    /**
     * Emite un código nuevo y devuelve el código en claro, solo para
     * enviarlo por correo (nunca se guarda ni se devuelve en la API).
     *
     * @param nombre       solo para registro (null en recuperación)
     * @param passwordHash solo para registro: contraseña ya en BCrypt
     * @throws TooManyRequestsException si se supera el límite de envíos
     */
    public String generar(String email, CodigoVerificacion.Tipo tipo, String nombre, String passwordHash) {
        return generar(email, tipo, nombre, null, null, null, null, passwordHash);
        }

        public String generarRegistro(String email, String dni, String nombres, String apellidos,
            String usuario, String passwordHash) {
            String nombreCompleto = UsuarioService.componerNombreCompleto(nombres, apellidos);
        return generar(email, CodigoVerificacion.Tipo.REGISTRO, nombreCompleto,
            dni, nombres, apellidos, usuario, passwordHash);
        }

        private String generar(String email, CodigoVerificacion.Tipo tipo, String nombre,
            String dni, String nombres, String apellidos, String usuario, String passwordHash) {
        LocalDateTime ahora = LocalDateTime.now();

        codigoRepository.findFirstByEmailAndTipoOrderByCreadoEnDescIdDesc(email, tipo)
                .map(ultimo -> ultimo.getCreadoEn().plusSeconds(reenvioSegundos))
                .filter(permitidoDesde -> permitidoDesde.isAfter(ahora))
                .ifPresent(permitidoDesde -> {
                    long espera = Math.max(1, Duration.between(ahora, permitidoDesde).toSeconds());
                    throw new TooManyRequestsException(
                            "Espera " + espera + " segundos antes de solicitar un nuevo código.");
                });

        if (codigoRepository.countByEmailAndTipoAndCreadoEnAfter(email, tipo, ahora.minusHours(1)) >= maxEnviosPorHora) {
            throw new TooManyRequestsException(
                    "Has solicitado demasiados códigos. Inténtalo de nuevo más tarde.");
        }

        codigoRepository.invalidarPendientes(email, tipo);

        String codigo = String.format("%06d", random.nextInt(1_000_000));

        CodigoVerificacion registro = new CodigoVerificacion();
        registro.setEmail(email);
        registro.setTipo(tipo);
        registro.setCodigoHash(passwordEncoder.encode(codigo));
        registro.setNombre(nombre);
        registro.setDni(dni);
        registro.setNombres(nombres);
        registro.setApellidos(apellidos);
        registro.setUsuario(usuario);
        registro.setPasswordHash(passwordHash);
        registro.setIntentos(0);
        registro.setUsado(false);
        registro.setCreadoEn(ahora);
        registro.setExpiraEn(ahora.plusMinutes(expiracionMinutos));
        codigoRepository.save(registro);

        return codigo;
    }

    /**
     * Invalida los códigos pendientes de un correo (p. ej. si el correo no
     * se pudo enviar y nadie recibió el código).
     */
    public void invalidar(String email, CodigoVerificacion.Tipo tipo) {
        codigoRepository.invalidarPendientes(email, tipo);
    }

    /**
     * Verifica el código y, si es correcto, lo marca como usado (un solo uso).
     *
     * @return el registro consumido (con nombre/passwordHash si es de registro)
     * @throws CodigoInvalidoException si es incorrecto, expiró, ya se usó o
     *                                 se agotaron los intentos
     */
    public CodigoVerificacion verificarYConsumir(String email, CodigoVerificacion.Tipo tipo, String codigo) {
        CodigoVerificacion registro = codigoRepository
                .findFirstByEmailAndTipoAndUsadoFalseOrderByCreadoEnDescIdDesc(email, tipo)
                .orElseThrow(() -> new CodigoInvalidoException(MENSAJE_CODIGO_INVALIDO));

        if (!registro.getExpiraEn().isAfter(LocalDateTime.now())) {
            registro.setUsado(true);
            codigoRepository.save(registro);
            throw new CodigoInvalidoException(MENSAJE_CODIGO_INVALIDO);
        }

        if (codigo == null || !passwordEncoder.matches(codigo.trim(), registro.getCodigoHash())) {
            registro.setIntentos(registro.getIntentos() + 1);
            if (registro.getIntentos() >= maxIntentos) {
                registro.setUsado(true);
                codigoRepository.save(registro);
                throw new CodigoInvalidoException("Demasiados intentos fallidos. Solicita un nuevo código.");
            }
            codigoRepository.save(registro);
            throw new CodigoInvalidoException(MENSAJE_CODIGO_INVALIDO);
        }

        registro.setUsado(true);
        return codigoRepository.save(registro);
    }
}
