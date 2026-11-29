package com.sportcourt.backend.config;

import com.sportcourt.backend.dto.UsuarioDTO;
import com.sportcourt.backend.service.UsuarioService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UsuarioService usuarioService;
    private final boolean enabled;
    private final String email;
    private final String password;
    private final String dni;
    private final String nombres;
    private final String apellidos;
    private final String usuario;

    public AdminBootstrapRunner(
            UsuarioService usuarioService,
            @Value("${SPORTCOURT_BOOTSTRAP_ADMIN_ENABLED:false}") boolean enabled,
            @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
            @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password,
            @Value("${ADMIN_BOOTSTRAP_DNI:}") String dni,
            @Value("${ADMIN_BOOTSTRAP_NOMBRES:}") String nombres,
            @Value("${ADMIN_BOOTSTRAP_APELLIDOS:}") String apellidos,
            @Value("${ADMIN_BOOTSTRAP_USUARIO:}") String usuario) {
        this.usuarioService = usuarioService;
        this.enabled = enabled;
        this.email = email;
        this.password = password;
        this.dni = dni;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.usuario = usuario;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!enabled) {
            return;
        }

        Optional<UsuarioDTO> admin = usuarioService.crearPrimerAdministrador(
                email, password, dni, nombres, apellidos, usuario);
        if (admin.isPresent()) {
            logger.info("Bootstrap del primer administrador completado. Desactive SPORTCOURT_BOOTSTRAP_ADMIN_ENABLED.");
        } else {
            logger.info("Bootstrap omitido: la tabla usuarios ya contiene registros.");
        }
    }
}
