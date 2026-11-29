package com.sportcourt.backend.service;

import com.sportcourt.backend.dto.SolicitudRegistroRequest;
import com.sportcourt.backend.dto.UsuarioDTO;
import com.sportcourt.backend.dto.VerificarRegistroRequest;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.model.CodigoVerificacion;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.UsuarioRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Registro público con verificación de correo.
 *
 * 1. solicitarCodigo: valida los datos, guarda un registro pendiente (con la
 *    contraseña ya en BCrypt) y envía un código al correo.
 * 2. verificar: si el código es correcto y vigente, crea la cuenta.
 *
 * Solo crea cuentas con rol "usuario": el rol nunca llega desde el cliente.
 */
@Service
@Transactional
public class RegistroService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;
    private final CodigoVerificacionService codigoService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    public RegistroService(
            UsuarioRepository usuarioRepository,
            UsuarioService usuarioService,
            CodigoVerificacionService codigoService,
            EmailService emailService,
            PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioService = usuarioService;
        this.codigoService = codigoService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Normaliza el correo para el registro y la recuperación: sin espacios y
     * en minúsculas, para no duplicar cuentas que solo difieren en mayúsculas.
     */
    static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Comprueba que las dos contraseñas coincidan y que quepan en BCrypt
     * (72 bytes como máximo; con tildes o ñ un carácter ocupa más de 1 byte).
     */
    static void validarPasswords(String password, String confirmarPassword) {
        if (!password.equals(confirmarPassword)) {
            throw new BusinessException("Las contraseñas no coinciden");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("La contraseña es demasiado larga");
        }
    }

    public void solicitarCodigo(SolicitudRegistroRequest solicitud) {
        String email = normalizarEmail(solicitud.getEmail());
        String dni = UsuarioService.normalizarDni(solicitud.getDni());
        String nombres = solicitud.getNombres().trim();
        String apellidos = solicitud.getApellidos().trim();
        String nombreCompleto = UsuarioService.componerNombreCompleto(nombres, apellidos);
        String usuario = UsuarioService.normalizarUsuario(solicitud.getUsuario());

        // Solo formato de usuario: rechaza también el dominio de administradores.
        usuarioService.validarEmailSegunRol(email, UsuarioService.ROL_CLIENTE);
        validarPasswords(solicitud.getPassword(), solicitud.getConfirmarPassword());

        if (usuarioRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new BusinessException("Ya existe una cuenta registrada con ese correo");
        }

        usuarioService.validarIdentidadParaRegistro(dni, usuario);

        String codigo = codigoService.generarRegistro(email, dni, nombres, apellidos, usuario,
            passwordEncoder.encode(solicitud.getPassword()));

        // Si el envío falla (ServicioCorreoException) la transacción se
        // revierte y el código no queda guardado.
        emailService.enviarCodigoRegistro(email, nombreCompleto, codigo,
            codigoService.getExpiracionMinutos());
    }

    /**
     * Sin rollback con BusinessException: un intento fallido del código debe
     * quedar contado aunque la petición termine en error.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public UsuarioDTO verificar(VerificarRegistroRequest solicitud) {
        String email = normalizarEmail(solicitud.getEmail());

        CodigoVerificacion pendiente = codigoService.verificarYConsumir(
                email, CodigoVerificacion.Tipo.REGISTRO, solicitud.getCodigo());

        // Se vuelve a comprobar: la cuenta pudo crearse mientras tanto.
        if (usuarioRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new BusinessException("Ya existe una cuenta registrada con ese correo");
        }

        if (pendiente.getDni() != null && pendiente.getUsuario() != null) {
            usuarioService.validarIdentidadParaRegistro(pendiente.getDni(), pendiente.getUsuario());
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(pendiente.getNombre());
        usuario.setDni(pendiente.getDni());
        usuario.setNombres(pendiente.getNombres());
        usuario.setApellidos(pendiente.getApellidos());
        usuario.setUsuario(pendiente.getUsuario());
        usuario.setEmail(email);
        usuario.setPassword(pendiente.getPasswordHash());
        usuario.setRol(UsuarioService.ROL_CLIENTE);
        usuario.setEstado(UsuarioService.ESTADO_ACTIVO);

        Usuario guardado = usuarioRepository.save(usuario);

        return usuarioService.obtenerUsuarioDTO(guardado.getId());
    }
}
