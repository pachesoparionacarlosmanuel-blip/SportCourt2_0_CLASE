package com.sportcourt.backend.service;

import com.sportcourt.backend.dto.UsuarioDTO;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.ResourceNotFoundException;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.UsuarioRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Servicio de negocio para usuarios
 * Maneja lógica de creación, lectura, actualización de usuarios
 */
@Service
@Transactional
public class UsuarioService {

    public static final String ROL_CLIENTE = "CLIENTE";
    public static final String ROL_USUARIO = ROL_CLIENTE;
    public static final String ROL_ADMIN = "ADMIN";
    public static final String ESTADO_ACTIVO = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private static final Pattern DNI_PERUANO = Pattern.compile("^\\d{8}$");

    // Usuario: cualquier correo con formato válido (Gmail, Outlook, Yahoo,
    // institucional, empresarial...). Sin lista cerrada de dominios: que el
    // correo exista se comprueba con el código enviado al registrarse.
    // Parte local sin puntos al inicio/fin ni seguidos; dominio con al menos
    // un punto y terminación de 2+ letras; 150 caracteres como máximo
    // (tamaño de la columna usuarios.email).
    private static final Pattern EMAIL_USUARIO = Pattern.compile(
            "^(?=.{3,150}$)[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*"
                    + "@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$");

    // Dominio reservado para las cuentas de administrador.
    private static final String DOMINIO_ADMIN = "sportcourt.com.pe";

    // Admin: PrimerNombrePrimerApellido_Administrador@sportcourt.com.pe
    // (dos palabras capitalizadas pegadas, sin separadores)
    private static final Pattern EMAIL_ADMIN = Pattern.compile(
            "^[A-Z][a-z]+[A-Z][a-z]+_Administrador@sportcourt\\.com\\.pe$",
            Pattern.CASE_INSENSITIVE);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private void validarQueQuedeUnAdminActivo(Usuario usuario, String nuevoRol, String nuevoEstado) {
        boolean adminActivoActual = esPerfilAdmin(usuario.getRol())
                && (usuario.getEstado() == null || ESTADO_ACTIVO.equalsIgnoreCase(usuario.getEstado()));
        boolean adminActivoDespues = ROL_ADMIN.equals(nuevoRol) && ESTADO_ACTIVO.equals(nuevoEstado);
        if (!adminActivoActual || adminActivoDespues) {
            return;
        }

        if (usuarioRepository.bloquearAdministradoresActivos().size() <= 1) {
            throw new BusinessException("No se puede dar de baja o cambiar el perfil del último administrador activo");
        }
    }

    /**
     * Valida que el email tenga el formato permitido para el rol que se
     * está guardando.
     *
     * @throws BusinessException si el rol no existe o el email no cumple
     */
    public void validarEmailSegunRol(String email, String rol) {
        String emailLimpio = email == null ? "" : email.trim();

        String perfil = normalizarRol(rol);
        if (ROL_CLIENTE.equals(perfil)) {
            if (!EMAIL_USUARIO.matcher(emailLimpio).matches()) {
                throw new BusinessException("El correo no tiene un formato válido");
            }
            if (esDominioAdmin(emailLimpio)) {
                throw new BusinessException(
                        "El dominio @" + DOMINIO_ADMIN + " está reservado para administradores");
            }
        } else if (ROL_ADMIN.equals(perfil)) {
            if (!EMAIL_ADMIN.matcher(emailLimpio).matches()) {
                throw new BusinessException(
                        "El correo de un administrador debe tener el formato "
                                + "PrimerNombrePrimerApellido_Administrador@sportcourt.com.pe "
                                + "(ejemplo: CarlosPacheco_Administrador@sportcourt.com.pe)");
            }
        } else {
            throw new BusinessException("Perfil no válido. Valores permitidos: CLIENTE, ADMIN");
        }
    }

    public static String normalizarDni(String dni) {
        String normalizado = dni == null ? "" : dni.trim();
        if (!DNI_PERUANO.matcher(normalizado).matches()) {
            throw new BusinessException("El DNI debe tener ocho dígitos");
        }
        return normalizado;
    }

    public static String normalizarUsuario(String usuario) {
        String normalizado = usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
        if (normalizado.isBlank() || normalizado.length() > 50) {
            throw new BusinessException("El nombre de usuario es requerido y no puede superar 50 caracteres");
        }
        return normalizado;
    }

    public static String componerNombreCompleto(String nombres, String apellidos) {
        String nombresLimpios = nombres == null ? "" : nombres.trim();
        String apellidosLimpios = apellidos == null ? "" : apellidos.trim();
        if (nombresLimpios.isBlank() || apellidosLimpios.isBlank()
                || nombresLimpios.length() > 100 || apellidosLimpios.length() > 100) {
            throw new BusinessException("Nombres y apellidos son obligatorios y no pueden superar 100 caracteres cada uno");
        }
        String nombreCompleto = nombresLimpios + " " + apellidosLimpios;
        if (nombreCompleto.length() > 201) {
            throw new BusinessException("El nombre completo no puede superar 201 caracteres");
        }
        return nombreCompleto;
    }

    public static boolean esPerfilCliente(String rol) {
        return rol != null && ("CLIENTE".equalsIgnoreCase(rol) || "usuario".equalsIgnoreCase(rol));
    }

    public static boolean esPerfilAdmin(String rol) {
        return rol != null && ("ADMIN".equalsIgnoreCase(rol) || "admin".equalsIgnoreCase(rol));
    }

    public static String perfilCanonico(String rol) {
        return esPerfilAdmin(rol) ? ROL_ADMIN : ROL_CLIENTE;
    }

    private String normalizarRol(String rol) {
        if (esPerfilAdmin(rol)) {
            return ROL_ADMIN;
        }
        if (esPerfilCliente(rol)) {
            return ROL_CLIENTE;
        }
        throw new BusinessException("Perfil no válido. Valores permitidos: CLIENTE, ADMIN");
    }

    private void validarIdentidadDisponible(String dni, String usuario, Integer idExcluir) {
        usuarioRepository.findByDni(dni)
                .filter(otro -> idExcluir == null || !otro.getId().equals(idExcluir))
                .ifPresent(otro -> {
                    throw new BusinessException("Ya existe una cuenta registrada con ese DNI");
                });
        usuarioRepository.findByUsuarioIgnoreCase(usuario)
                .filter(otro -> idExcluir == null || !otro.getId().equals(idExcluir))
                .ifPresent(otro -> {
                    throw new BusinessException("Ya existe una cuenta con ese nombre de usuario");
                });
    }

    public void validarIdentidadParaRegistro(String dni, String usuario) {
        validarIdentidadDisponible(normalizarDni(dni), normalizarUsuario(usuario), null);
    }

    /**
     * Indica si el correo pertenece al dominio de administradores
     * (sportcourt.com.pe o un subdominio suyo).
     */
    public static boolean esDominioAdmin(String email) {
        String dominio = email == null ? "" : email.trim().toLowerCase();
        dominio = dominio.substring(dominio.lastIndexOf('@') + 1);
        return dominio.equals(DOMINIO_ADMIN) || dominio.endsWith("." + DOMINIO_ADMIN);
    }

    /**
     * Crear un usuario nuevo.
     * Valida formato del email según el rol, email duplicado y contraseña.
     */
    public UsuarioDTO crearUsuario(UsuarioDTO dto) {
        String rol = normalizarRol(dto.getRol());
        String dni = normalizarDni(dto.getDni());
        String usuarioNombre = normalizarUsuario(dto.getUsuario());
        String email = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        validarEmailSegunRol(email, rol);
        validarIdentidadDisponible(dni, usuarioNombre, null);

        if (usuarioRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new BusinessException("Ya existe un usuario registrado con el email " + email);
        }

        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new BusinessException("La contraseña es requerida");
        }

        Usuario usuario = new Usuario();
        aplicarDatosPersonales(usuario, dni, dto.getNombres(), dto.getApellidos(), usuarioNombre);
        usuario.setEmail(email);
        usuario.setRol(rol);
        usuario.setEstado(normalizarEstado(dto.getEstado()));
        usuario.setPassword(passwordEncoder.encode(dto.getPassword()));

        return aDTO(usuarioRepository.save(usuario));
    }

    /**
     * Crea el primer administrador únicamente cuando la tabla usuarios está
     * vacía. La transacción serializable evita que otro registro se inserte
     * concurrentemente entre la comprobación y el guardado.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Optional<UsuarioDTO> crearPrimerAdministrador(
            String email,
            String password,
            String dni,
            String nombres,
            String apellidos,
            String usuarioNombre) {
        if (usuarioRepository.count() != 0) {
            return Optional.empty();
        }

        exigirValorBootstrap(email, "ADMIN_BOOTSTRAP_EMAIL");
        exigirValorBootstrap(password, "ADMIN_BOOTSTRAP_PASSWORD");
        exigirValorBootstrap(dni, "ADMIN_BOOTSTRAP_DNI");
        exigirValorBootstrap(nombres, "ADMIN_BOOTSTRAP_NOMBRES");
        exigirValorBootstrap(apellidos, "ADMIN_BOOTSTRAP_APELLIDOS");
        exigirValorBootstrap(usuarioNombre, "ADMIN_BOOTSTRAP_USUARIO");

        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(
                    "ADMIN_BOOTSTRAP_PASSWORD debe tener al menos 8 caracteres y no superar 72 bytes UTF-8");
        }

        String nombreCompleto = componerNombreCompleto(nombres, apellidos);
        UsuarioDTO dto = new UsuarioDTO();
        dto.setNombre(nombreCompleto);
        dto.setEmail(email);
        dto.setPassword(password);
        dto.setDni(normalizarDni(dni));
        dto.setNombres(nombres.trim());
        dto.setApellidos(apellidos.trim());
        dto.setUsuario(normalizarUsuario(usuarioNombre));
        dto.setRol(ROL_ADMIN);
        dto.setEstado(ESTADO_ACTIVO);

        return Optional.of(crearUsuario(dto));
    }

    private static void exigirValorBootstrap(String valor, String nombreVariable) {
        if (valor == null || valor.isBlank()) {
            throw new BusinessException("Falta configurar la variable requerida " + nombreVariable);
        }
    }

    /**
     * Modificar un usuario existente.
     * La regla del email se aplica según el rol que se va a guardar, así que
     * cambiar de rol sin cambiar el correo (o viceversa) también se valida.
     * La contraseña solo se cambia si viene informada.
     */
    public UsuarioDTO actualizarUsuario(Integer id, UsuarioDTO dto) {
        Usuario usuario = obtenerUsuario(id);

        String rol = normalizarRol(dto.getRol());
        String estado = normalizarEstado(dto.getEstado());
        String dni = normalizarDni(dto.getDni());
        String usuarioNombre = normalizarUsuario(dto.getUsuario());
        String email = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        validarQueQuedeUnAdminActivo(usuario, rol, estado);
        validarEmailSegunRol(email, rol);
        validarIdentidadDisponible(dni, usuarioNombre, id);

        usuarioRepository.findByEmailIgnoreCase(email)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw new BusinessException("Ya existe un usuario registrado con el email " + email);
                });

        aplicarDatosPersonales(usuario, dni, dto.getNombres(), dto.getApellidos(), usuarioNombre);
        usuario.setEmail(email);
        usuario.setRol(rol);
        usuario.setEstado(estado);

        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(dto.getPassword()));
        }

        return aDTO(usuarioRepository.save(usuario));
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return ESTADO_ACTIVO;
        }
        String normalizado = estado.trim().toUpperCase(Locale.ROOT);
        if (!ESTADO_ACTIVO.equals(normalizado) && !ESTADO_INACTIVO.equals(normalizado)) {
            throw new BusinessException("Estado no válido. Valores permitidos: ACTIVO, INACTIVO");
        }
        return normalizado;
    }

    private void aplicarDatosPersonales(Usuario usuario, String dni, String nombres,
            String apellidos, String usuarioNombre) {
        String nombresLimpios = nombres.trim();
        String apellidosLimpios = apellidos.trim();
        usuario.setDni(dni);
        usuario.setNombres(nombresLimpios);
        usuario.setApellidos(apellidosLimpios);
        usuario.setUsuario(usuarioNombre);
        usuario.setNombre(componerNombreCompleto(nombresLimpios, apellidosLimpios));
    }

    private UsuarioDTO aDTO(Usuario usuario) {
        UsuarioDTO dto = new UsuarioDTO(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                perfilCanonico(usuario.getRol()));
        dto.setDni(usuario.getDni());
        dto.setNombres(usuario.getNombres());
        dto.setApellidos(usuario.getApellidos());
        dto.setUsuario(usuario.getUsuario());
        dto.setEstado(usuario.getEstado() == null ? ESTADO_ACTIVO : usuario.getEstado().toUpperCase(Locale.ROOT));
        return dto;
    }

    /**
     * Obtener usuario por ID
     *
     * @param id ID del usuario
     * @return Usuario encontrado
     * @throws ResourceNotFoundException si no existe
     */
    public Usuario obtenerUsuario(Integer id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + id + " no encontrado"));
    }

    /**
     * Obtener usuario por email.
     * Se utiliza para identificar al usuario autenticado.
     *
     * @param email Email del usuario autenticado
     * @return Usuario encontrado
     * @throws ResourceNotFoundException si no existe
     */
    public Usuario obtenerUsuarioPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    /**
     * Listar todos los usuarios
     *
     * @return Lista de usuarios
     */
    public List<Usuario> listarUsuarios() {
        return usuarioRepository.findAll();
    }

    /**
     * Obtener todos los usuarios como DTOs.
     * Nunca expone las contraseñas.
     */
    public List<UsuarioDTO> listarUsuariosDTO() {
        return buscarUsuariosDTO(null);
    }

    public List<UsuarioDTO> buscarUsuariosDTO(String termino) {
        String busqueda = termino == null ? "" : termino.trim().toLowerCase(Locale.ROOT);
        List<Usuario> usuarios = busqueda.isBlank()
                ? usuarioRepository.findAll()
                : usuarioRepository.buscarPorTermino(busqueda);
        return usuarios.stream().map(this::aDTO).toList();
    }

    /**
     * Obtener usuario como DTO (sin contraseña)
     *
     * @param id ID del usuario
     * @return UsuarioDTO sin campos sensibles
     */
    public UsuarioDTO obtenerUsuarioDTO(Integer id) {
        Usuario usuario = obtenerUsuario(id);
        return aDTO(usuario);
    }

    /**
     * Verificar que un usuario existe
     *
     * @param usuarioId ID del usuario
     * @throws ResourceNotFoundException si no existe
     */
    public void verificarUsuarioExiste(Integer usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new ResourceNotFoundException("Usuario con ID " + usuarioId + " no encontrado");
        }
    }
}
