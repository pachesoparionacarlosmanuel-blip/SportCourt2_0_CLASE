package com.sportcourt.backend.service;

import com.sportcourt.backend.dto.RestablecerPasswordRequest;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.CodigoInvalidoException;
import com.sportcourt.backend.exception.ServicioCorreoException;
import com.sportcourt.backend.exception.TooManyRequestsException;
import com.sportcourt.backend.model.CodigoVerificacion;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.UsuarioRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Recuperación de contraseña mediante código enviado al correo.
 *
 * Solo aplica a cuentas con rol "usuario". Los administradores no reciben
 * códigos: su contraseña la cambia otro administrador desde el panel.
 *
 * La solicitud nunca revela si el correo está registrado, si es de un
 * administrador, si se alcanzó el límite de envíos ni si el correo falló:
 * siempre termina con la misma respuesta genérica.
 */
@Service
@Transactional(noRollbackFor = BusinessException.class)
public class RecuperacionPasswordService {

    private static final Logger log = LoggerFactory.getLogger(RecuperacionPasswordService.class);

    private final UsuarioRepository usuarioRepository;
    private final CodigoVerificacionService codigoService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    public RecuperacionPasswordService(
            UsuarioRepository usuarioRepository,
            CodigoVerificacionService codigoService,
            EmailService emailService,
            PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.codigoService = codigoService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    public void solicitarCodigo(String emailSolicitado) {
        String email = RegistroService.normalizarEmail(emailSolicitado);

        Optional<Usuario> usuario = usuarioRepository.findByEmailIgnoreCase(email)
            .filter(u -> UsuarioService.esPerfilCliente(u.getRol()));
        if (usuario.isEmpty()) {
            return;
        }

        try {
            String codigo = codigoService.generar(email, CodigoVerificacion.Tipo.RECUPERACION, null, null);
            emailService.enviarCodigoRecuperacion(email, codigo, codigoService.getExpiracionMinutos());
        } catch (TooManyRequestsException e) {
            log.warn("Límite de códigos de recuperación alcanzado para un usuario");
        } catch (ServicioCorreoException e) {
            // El código ya generado queda inservible: nadie lo recibió.
            codigoService.invalidar(email, CodigoVerificacion.Tipo.RECUPERACION);
            log.error("No se pudo enviar el código de recuperación: {}", e.getMessage());
        }
    }

    public void restablecer(RestablecerPasswordRequest solicitud) {
        String email = RegistroService.normalizarEmail(solicitud.getEmail());

        RegistroService.validarPasswords(solicitud.getPassword(), solicitud.getConfirmarPassword());

        codigoService.verificarYConsumir(email, CodigoVerificacion.Tipo.RECUPERACION, solicitud.getCodigo());

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
            .filter(u -> UsuarioService.esPerfilCliente(u.getRol()))
                .orElseThrow(() -> new CodigoInvalidoException(CodigoVerificacionService.MENSAJE_CODIGO_INVALIDO));

        usuario.setPassword(passwordEncoder.encode(solicitud.getPassword()));
        usuarioRepository.save(usuario);
    }
}
