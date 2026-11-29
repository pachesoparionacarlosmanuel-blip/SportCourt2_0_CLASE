package com.sportcourt.backend.service;

import com.sportcourt.backend.dto.UsuarioDTO;
import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.ResourceNotFoundException;
import com.sportcourt.backend.model.Usuario;
import com.sportcourt.backend.repository.UsuarioRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UsuarioService - Tests Unitarios")
public class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService usuarioService;

    private Usuario mockUsuario;

    @BeforeEach
    void setUp() {
        mockUsuario = new Usuario();
        mockUsuario.setId(1);
        mockUsuario.setNombre("Juan Pérez");
        mockUsuario.setEmail("juan@example.com");
        mockUsuario.setDni("12345678");
        mockUsuario.setNombres("Juan");
        mockUsuario.setApellidos("Pérez");
        mockUsuario.setUsuario("juan");
        mockUsuario.setPassword("hashedPassword123");
        mockUsuario.setRol("usuario");
        mockUsuario.setEstado("ACTIVO");
    }

    private UsuarioDTO usuarioDto(Integer id, String nombre, String email, String rol, String dni, String usuario) {
        UsuarioDTO dto = new UsuarioDTO(id, nombre, email, rol);
        String[] nombres = nombre.trim().split("\\s+", 2);
        dto.setNombres(nombres[0]);
        dto.setApellidos(nombres.length > 1 ? nombres[1] : "Prueba");
        dto.setDni(dni);
        dto.setUsuario(usuario);
        dto.setEstado("ACTIVO");
        return dto;
    }

    @Test
    @DisplayName("✅ Obtener usuario existente")
    void obtenerUsuarioExistente() {
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));

        Usuario resultado = usuarioService.obtenerUsuario(1);

        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        assertEquals("Juan Pérez", resultado.getNombre());
        verify(usuarioRepository).findById(1);
    }

    @Test
    @DisplayName("❌ Obtener usuario no existente")
    void obtenerUsuarioNoExistente() {
        when(usuarioRepository.findById(999)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> {
            usuarioService.obtenerUsuario(999);
        });
    }

    @Test
    @DisplayName("✅ Listar todos los usuarios")
    void listarUsuarios() {
        List<Usuario> usuarios = List.of(mockUsuario);
        when(usuarioRepository.findAll()).thenReturn(usuarios);

        List<Usuario> resultado = usuarioService.listarUsuarios();

        assertNotNull(resultado);
        assertEquals(1, resultado.size());
        verify(usuarioRepository).findAll();
    }

    @Test
    @DisplayName("✅ Obtener usuario como DTO (sin password)")
    void obtenerUsuarioDTOSinPassword() {
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));

        UsuarioDTO resultado = usuarioService.obtenerUsuarioDTO(1);

        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        assertEquals("Juan Pérez", resultado.getNombre());
        assertEquals("juan@example.com", resultado.getEmail());
        assertEquals("CLIENTE", resultado.getRol());
        verify(usuarioRepository).findById(1);
    }

    @Test
    @DisplayName("✅ Verificar usuario existe")
    void verificarUsuarioExiste() {
        when(usuarioRepository.existsById(1)).thenReturn(true);

        // No debe lanzar excepción
        usuarioService.verificarUsuarioExiste(1);
        verify(usuarioRepository).existsById(1);
    }

    @Test
    @DisplayName("❌ Verificar usuario no existe - lanza ResourceNotFoundException")
    void verificarUsuarioNoExiste() {
        when(usuarioRepository.existsById(999)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> {
            usuarioService.verificarUsuarioExiste(999);
        });
        verify(usuarioRepository).existsById(999);
    }

    // =================================================
    // Formato de email según el rol
    // =================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "victor151994alianza@gmail.com",
            "Milagros06alejo@gmail.com",
            "carlospacheco200319@gmail.com",
            "victor.xc@hotmail.com",
            "carlos_250198@hotmail.com",
            "persona@outlook.com",
            "persona@yahoo.com",
            "persona@icloud.com",
            "persona@proton.me",
            "persona@universidad.edu.pe",
            "persona@empresa.com",
            "persona@empresa.pe",
            "carlos@gmail.com.pe",
            "carlos@hotmail.es",
            "nombre.apellido+reservas@mi-empresa.com"
    })
    @DisplayName("✅ Email válido para rol usuario (cualquier proveedor, sin lista cerrada)")
    void emailValidoParaUsuario(String email) {
        assertDoesNotThrow(() -> usuarioService.validarEmailSegunRol(email, "usuario"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "persona",
            "persona@",
            "@gmail.com",
            "persona@empresa",
            "persona@empresa.c",
            "persona@@gmail.com",
            "per sona@gmail.com",
            ".persona@gmail.com",
            "persona.@gmail.com",
            "per..sona@gmail.com",
            "persona@-empresa.com",
            "persona@empresa..com"
    })
    @DisplayName("❌ Email con formato inválido para rol usuario")
    void emailFormatoInvalidoParaUsuario(String email) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> usuarioService.validarEmailSegunRol(email, "usuario"));
        assertTrue(ex.getMessage().contains("formato válido"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CarlosPacheco_Administrador@sportcourt.com.pe",
            "cualquiera@sportcourt.com.pe",
            "CUALQUIERA@SPORTCOURT.COM.PE",
            "alguien@mail.sportcourt.com.pe"
    })
    @DisplayName("❌ Un usuario no puede usar el dominio reservado de administradores")
    void emailDominioAdminRechazadoParaUsuario(String email) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> usuarioService.validarEmailSegunRol(email, "usuario"));
        assertTrue(ex.getMessage().contains("reservado para administradores"));
    }

    @Test
    @DisplayName("❌ Email de más de 150 caracteres rechazado para rol usuario")
    void emailDemasiadoLargoParaUsuario() {
        String email = "a".repeat(140) + "@gmail.com.pe";
        assertThrows(BusinessException.class,
                () -> usuarioService.validarEmailSegunRol(email, "usuario"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CarlosPacheco_Administrador@sportcourt.com.pe",
            "carlospacheco_administrador@sportcourt.com.pe",
            "VictorPacheco_Administrador@sportcourt.com.pe",
            "BrissaTaquiri_Administrador@sportcourt.com.pe",
            "MariaTaquri_Administrador@sportcourt.com.pe"
    })
    @DisplayName("✅ Email válido para rol admin")
    void emailValidoParaAdmin(String email) {
        assertDoesNotThrow(() -> usuarioService.validarEmailSegunRol(email, "admin"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CarlosPacheco@gmail.com",
            "carlos_250198@hotmail.com",
            "CarlosPacheco@sportcourt.com.pe",
            "Carlos_Pacheco_Administrador@sportcourt.com.pe",
            "Leo_Administrador@sportcourt.com.pe",
            "CarlosPacheco_Administrador@sportcourt.com",
            "CarlosPacheco_Administrador@gmail.com",
            "CarlosPacheco_Administrador@sportcourt.net",
            "CarlosPacheco_Administrador@sportcourt.com.pe.evil"
    })
    @DisplayName("❌ Email inválido para rol admin")
    void emailInvalidoParaAdmin(String email) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> usuarioService.validarEmailSegunRol(email, "admin"));
        assertTrue(ex.getMessage().contains("_Administrador@sportcourt.com.pe"));
    }

    @Test
    @DisplayName("❌ Rol desconocido es rechazado")
    void rolDesconocidoRechazado() {
        assertThrows(BusinessException.class,
                () -> usuarioService.validarEmailSegunRol("victor.xc@hotmail.com", "superusuario"));
    }

    // =================================================
    // Crear usuario
    // =================================================

    @Test
    @DisplayName("✅ Crear usuario con Gmail guarda la contraseña encriptada")
    void crearUsuarioValido() {
        UsuarioDTO dto = usuarioDto(null, "Victor", "victor151994alianza@gmail.com", "usuario", "12345678", "victor");
        dto.setPassword("Clave123");
        when(usuarioRepository.findByEmailIgnoreCase("victor151994alianza@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Clave123")).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(10);
            return u;
        });

        UsuarioDTO resultado = usuarioService.crearUsuario(dto);

        assertEquals(10, resultado.getId());
        assertEquals("CLIENTE", resultado.getRol());
        assertNull(resultado.getPassword());
        verify(usuarioRepository).save(argThat(u -> "hash".equals(u.getPassword())));
    }

    @Test
    @DisplayName("✅ Crear administrador con formato _Administrador@sportcourt.com.pe")
    void crearAdminValido() {
        UsuarioDTO dto = usuarioDto(null, "Carlos Pacheco",
            "CarlosPacheco_Administrador@sportcourt.com.pe", "admin", "12345679", "carlos");
        dto.setPassword("Admin123");
        when(usuarioRepository.findByEmailIgnoreCase("carlospacheco_administrador@sportcourt.com.pe"))
                .thenReturn(Optional.empty());
        when(passwordEncoder.encode("Admin123")).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioDTO resultado = usuarioService.crearUsuario(dto);

        assertEquals("ADMIN", resultado.getRol());
        assertEquals("carlospacheco_administrador@sportcourt.com.pe", resultado.getEmail());
    }

    @Test
    @DisplayName("✅ Bootstrap guarda un único administrador con contraseña BCrypt")
    void bootstrapPrimerAdminGuardaPasswordBcrypt() {
        PasswordEncoder bcrypt = new BCryptPasswordEncoder(10);
        UsuarioService service = new UsuarioService(usuarioRepository, bcrypt);
        when(usuarioRepository.count()).thenReturn(0L);
        when(usuarioRepository.findByDni("12345679")).thenReturn(Optional.empty());
        when(usuarioRepository.findByUsuarioIgnoreCase("carlos")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmailIgnoreCase("carlospacheco_administrador@sportcourt.com.pe"))
                .thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario admin = invocation.getArgument(0);
            admin.setId(42);
            return admin;
        });

        var resultado = service.crearPrimerAdministrador(
                "CarlosPacheco_Administrador@sportcourt.com.pe",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos");

        assertTrue(resultado.isPresent());
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario guardado = captor.getValue();
        assertEquals("ADMIN", guardado.getRol());
        assertEquals("ACTIVO", guardado.getEstado());
        assertEquals("carlospacheco_administrador@sportcourt.com.pe", guardado.getEmail());
        assertNotEquals("ClaveBootstrap123", guardado.getPassword());
        assertTrue(guardado.getPassword().startsWith("$2"));
        assertTrue(bcrypt.matches("ClaveBootstrap123", guardado.getPassword()));
    }

    @Test
    @DisplayName("⛔ Bootstrap no crea duplicados cuando ya existe un usuario")
    void bootstrapNoCreaAdminSiYaHayUsuarios() {
        when(usuarioRepository.count()).thenReturn(1L);

        var resultado = usuarioService.crearPrimerAdministrador(
                "CarlosPacheco_Administrador@sportcourt.com.pe",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos");

        assertTrue(resultado.isEmpty());
        verify(usuarioRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("⛔ Bootstrap rechaza correo ADMIN inválido sin guardar")
    void bootstrapRechazaCorreoAdminInvalido() {
        when(usuarioRepository.count()).thenReturn(0L);

        assertThrows(BusinessException.class, () -> usuarioService.crearPrimerAdministrador(
                "CarlosPacheco_Administrador@dominio-incorrecto.com",
                "ClaveBootstrap123",
                "12345679",
                "Carlos",
                "Pacheco",
                "Carlos"));

        verify(usuarioRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("⛔ Bootstrap rechaza variables requeridas ausentes")
    void bootstrapRechazaVariableRequeridaAusente() {
        when(usuarioRepository.count()).thenReturn(0L);

        BusinessException error = assertThrows(BusinessException.class,
                () -> usuarioService.crearPrimerAdministrador(
                        "CarlosPacheco_Administrador@sportcourt.com.pe",
                        "ClaveBootstrap123",
                        null,
                        "Carlos",
                        "Pacheco",
                        "Carlos"));

        assertTrue(error.getMessage().contains("ADMIN_BOOTSTRAP_DNI"));
        verify(usuarioRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("❌ Crear administrador con Gmail es rechazado y no se guarda")
    void crearAdminConGmailRechazado() {
        UsuarioDTO dto = usuarioDto(null, "Carlos", "carlospacheco200319@gmail.com", "admin", "12345670", "carlos");
        dto.setPassword("Admin123");

        assertThrows(BusinessException.class, () -> usuarioService.crearUsuario(dto));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("❌ Crear usuario con email duplicado es rechazado")
    void crearUsuarioEmailDuplicado() {
        UsuarioDTO dto = usuarioDto(null, "Victor", "victor.xc@hotmail.com", "usuario", "12345671", "victorx");
        dto.setPassword("Clave123");
        when(usuarioRepository.findByEmailIgnoreCase("victor.xc@hotmail.com")).thenReturn(Optional.of(mockUsuario));

        BusinessException ex = assertThrows(BusinessException.class, () -> usuarioService.crearUsuario(dto));
        assertTrue(ex.getMessage().contains("Ya existe"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("❌ Crear usuario sin contraseña es rechazado")
    void crearUsuarioSinPassword() {
        UsuarioDTO dto = usuarioDto(null, "Victor", "victor.xc@hotmail.com", "usuario", "12345672", "victory");
        when(usuarioRepository.findByEmailIgnoreCase("victor.xc@hotmail.com")).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> usuarioService.crearUsuario(dto));
        verify(usuarioRepository, never()).save(any());
    }

    // =================================================
    // Modificar usuario
    // =================================================

    @Test
    @DisplayName("❌ Cambiar rol a admin manteniendo correo Gmail es rechazado")
    void actualizarRolAAdminConGmailRechazado() {
        mockUsuario.setEmail("victor151994alianza@gmail.com");
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));
        UsuarioDTO dto = usuarioDto(1, "Juan Pérez", "victor151994alianza@gmail.com", "admin", "12345678", "juan");

        assertThrows(BusinessException.class, () -> usuarioService.actualizarUsuario(1, dto));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("❌ Administrador no puede cambiar su correo a Hotmail")
    void actualizarAdminConHotmailRechazado() {
        mockUsuario.setEmail("CarlosPacheco_Administrador@sportcourt.com.pe");
        mockUsuario.setRol("admin");
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));
        UsuarioDTO dto = usuarioDto(1, "Carlos Pacheco", "carlos_250198@hotmail.com", "admin", "12345678", "carlos");

        assertThrows(BusinessException.class, () -> usuarioService.actualizarUsuario(1, dto));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("❌ Modificar email a uno que pertenece a otro usuario es rechazado")
    void actualizarEmailDuplicado() {
        Usuario otro = new Usuario();
        otro.setId(2);
        otro.setEmail("victor.xc@hotmail.com");
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));
        when(usuarioRepository.findByEmailIgnoreCase("victor.xc@hotmail.com")).thenReturn(Optional.of(otro));
        UsuarioDTO dto = usuarioDto(1, "Juan Pérez", "victor.xc@hotmail.com", "usuario", "12345678", "juan");

        assertThrows(BusinessException.class, () -> usuarioService.actualizarUsuario(1, dto));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("✅ Modificar usuario conservando su propio email y sin cambiar contraseña")
    void actualizarUsuarioValido() {
        mockUsuario.setEmail("victor.xc@hotmail.com");
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(mockUsuario));
        when(usuarioRepository.findByEmailIgnoreCase("victor.xc@hotmail.com")).thenReturn(Optional.of(mockUsuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        UsuarioDTO dto = usuarioDto(1, "Victor X", "victor.xc@hotmail.com", "usuario", "12345678", "victorx");

        UsuarioDTO resultado = usuarioService.actualizarUsuario(1, dto);

        assertEquals("Victor X", resultado.getNombre());
        assertEquals("hashedPassword123", mockUsuario.getPassword());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("❌ DNI duplicado es rechazado")
    void dniDuplicado() {
        UsuarioDTO dto = usuarioDto(null, "Victor", "victor151994alianza@gmail.com", "usuario", "12345678", "nuevo");
        when(usuarioRepository.findByDni("12345678")).thenReturn(Optional.of(mockUsuario));

        BusinessException ex = assertThrows(BusinessException.class, () -> usuarioService.crearUsuario(dto));

        assertTrue(ex.getMessage().contains("DNI"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("❌ Nombre de usuario duplicado sin distinguir mayúsculas es rechazado")
    void usuarioDuplicado() {
        UsuarioDTO dto = usuarioDto(null, "Victor", "victor151994alianza@gmail.com", "usuario", "87654321", "JUAN");
        when(usuarioRepository.findByUsuarioIgnoreCase("juan")).thenReturn(Optional.of(mockUsuario));

        BusinessException ex = assertThrows(BusinessException.class, () -> usuarioService.crearUsuario(dto));

        assertTrue(ex.getMessage().contains("usuario"));
        verify(usuarioRepository, never()).save(any());
    }
}
