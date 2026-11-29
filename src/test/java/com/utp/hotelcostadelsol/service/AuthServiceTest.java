package com.utp.hotelcostadelsol.service;
import com.utp.hotelcostadelsol.dao.DataAccessException;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.LoginAttemptLimiter;
import com.utp.hotelcostadelsol.security.PasswordEncoder;
import com.utp.hotelcostadelsol.security.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias TDD para AuthService (login por correo/usuario, bloqueo temporal,
 * registro publico de clientes y actualizacion de perfil).
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private IUsuarioDAO usuarioDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    private LoginAttemptLimiter limiter;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        limiter = new LoginAttemptLimiter(5, 15);
        authService = new AuthService(usuarioDAO, auditoriaDAO, limiter);
    }

    @Test
    @DisplayName("Debe autenticar por correo y limpiar hash y contador de intentos")
    void shouldAuthenticateByEmailAndClearPasswordHash() {
        UsuarioDTO user = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.com", "ACTIVO");
        user.setPasswordHash("secret-hash");
        when(usuarioDAO.validarCredenciales("joel@correo.com", "client123")).thenReturn(Optional.of(user));

        limiter.registrarFallo("joel@correo.com");
        UsuarioDTO result = authService.autenticar("joel@correo.com", "client123");

        assertNotNull(result);
        assertNull(result.getPasswordHash());
        assertEquals(0, limiter.obtenerIntentos("joel@correo.com"));
        verify(auditoriaDAO).registrarEvento(any());
    }

    @Test
    @DisplayName("Debe bloquear acceso tras 5 intentos fallidos")
    void shouldBlockAfterFiveFailedLoginAttempts() {
        when(usuarioDAO.validarCredenciales(anyString(), anyString())).thenReturn(Optional.empty());

        for (int i = 0; i < 5; i++) {
            assertNull(authService.autenticar("usuarioX", "wrong"));
        }

        assertThrows(IllegalStateException.class, () -> authService.autenticar("usuarioX", "wrong"));
    }

    @Test
    @DisplayName("Debe registrar cliente forzando ROLE_CLIENTE y rechazar correo duplicado")
    void shouldRegisterClientForcingRoleClienteAndRejectDuplicateEmail() {
        when(usuarioDAO.existsByEmail("nuevo@correo.com", null)).thenReturn(false);
        when(usuarioDAO.existsByUsername("nuevoUser", null)).thenReturn(false);
        when(usuarioDAO.existsByDocumento("70889900", null)).thenReturn(false);
        when(usuarioDAO.registrarCliente(any(UsuarioDTO.class), anyString())).thenAnswer(inv -> {
            UsuarioDTO u = inv.getArgument(0);
            u.setIdUsuario(99);
            return u;
        });

        UsuarioDTO creado = authService.registrarCliente(
                "Ana Perez", "DNI", "70889900", "nuevo@correo.com", "999888777", "nuevoUser", "clave123"
        );

        assertEquals(99, creado.getIdUsuario());
        assertEquals(Rol.ROLE_CLIENTE.getCodigo(), creado.getRolCodigo());

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(usuarioDAO).registrarCliente(any(UsuarioDTO.class), hashCaptor.capture());
        assertTrue(PasswordEncoder.verifyPassword("clave123", hashCaptor.getValue()));

        when(usuarioDAO.existsByEmail("duplicado@correo.com", null)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> authService.registrarCliente(
                "Ana Perez", "DNI", "70889901", "duplicado@correo.com", "999888777", "otroUser", "clave123"
        ));
    }

    @Test
    @DisplayName("Debe exigir contrasena actual al cambiar correo o contrasena en perfil")
    void shouldRequireCurrentPasswordWhenChangingEmailOrPassword() {
        UsuarioDTO actual = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.com", "ACTIVO");
        actual.setPasswordHash(PasswordEncoder.hashPassword("actual123"));
        actual.setDocumentoTipo("DNI");
        actual.setDocumentoNumero("70334455");
        actual.setTelefono("987654323");

        when(usuarioDAO.findById(3)).thenReturn(Optional.of(actual));
        when(usuarioDAO.existsByEmail(anyString(), eq(3))).thenReturn(false);
        when(usuarioDAO.existsByDocumento(anyString(), eq(3))).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> authService.actualizarPerfil(
                3, "Joel Cori", "DNI", "70334455", "nuevo@correo.com", "987654323", "incorrecta", null
        ));

        when(usuarioDAO.actualizarPerfil(any(UsuarioDTO.class))).thenReturn(true);
        when(usuarioDAO.actualizarPassword(eq(3), anyString())).thenReturn(true);

        UsuarioDTO actualizado = authService.actualizarPerfil(
                3, "Joel Cori", "DNI", "70334455", "nuevo@correo.com", "987654323", "actual123", "nueva456"
        );

        assertEquals("nuevo@correo.com", actualizado.getEmail());
        verify(usuarioDAO).actualizarPassword(eq(3), anyString());
        verify(auditoriaDAO).registrarEvento(any());
    }

    @org.junit.jupiter.api.AfterEach
    void clearRequestContext() {
        com.utp.hotelcostadelsol.security.AuditRequestContext.clear();
    }

    @Test
    @DisplayName("El login compara la contrasena tal como se escribio, igual que el registro")
    void shouldNotTrimPasswordAtLogin() {
        when(usuarioDAO.validarCredenciales("cliente", " clave con espacios ")).thenReturn(Optional.empty());

        authService.autenticar("cliente", " clave con espacios ");

        verify(usuarioDAO).validarCredenciales("cliente", " clave con espacios ");
    }

    @Test
    @DisplayName("Debe rechazar un nombre de usuario con forma de correo para que no suplante el correo de otra cuenta")
    void shouldRejectUsernameThatLooksLikeEmail() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> authService.registrarCliente(
                "Ana Perez", "DNI", "70889902", "ana@correo.com", "999888777", "joel@correo.com", "clave123"
        ));
        assertTrue(ex.getMessage().toLowerCase().contains("usuario"));
        verify(usuarioDAO, never()).registrarCliente(any(), anyString());
    }

    @Test
    @DisplayName("El perfil no reporta exito si la nueva contrasena no se guardo")
    void shouldFailProfileUpdateWhenPasswordIsNotSaved() {
        UsuarioDTO actual = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.com", "ACTIVO");
        actual.setPasswordHash(PasswordEncoder.hashPassword("actual123"));
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(actual));
        when(usuarioDAO.actualizarPerfil(any(UsuarioDTO.class))).thenReturn(true);
        when(usuarioDAO.actualizarPassword(eq(3), anyString())).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> authService.actualizarPerfil(
                3, "Joel Cori", "DNI", "70334455", "joel@correo.com", "987654323", "actual123", "nueva456"
        ));
    }

    @Test
    @DisplayName("Los intentos fallidos desde una direccion no bloquean al titular que entra desde otra")
    void shouldNotLockAccountForOtherAddresses() {
        UsuarioDTO admin = new UsuarioDTO(1, 1, "ROLE_ADMIN", "Administrador General",
                "admin", "Max Rivera", "admin@hotel.com", "ACTIVO");
        when(usuarioDAO.validarCredenciales("admin", "wrong")).thenReturn(Optional.empty());
        when(usuarioDAO.validarCredenciales("admin", "admin123")).thenReturn(Optional.of(admin));

        com.utp.hotelcostadelsol.security.AuditRequestContext.setClientIp("203.0.113.9");
        for (int i = 0; i < 5; i++) {
            assertNull(authService.autenticar("admin", "wrong"));
        }
        assertThrows(IllegalStateException.class, () -> authService.autenticar("admin", "admin123"));

        com.utp.hotelcostadelsol.security.AuditRequestContext.setClientIp("198.51.100.20");
        assertNotNull(authService.autenticar("admin", "admin123"));
    }

    @Test
    @DisplayName("Usuario y correo de una misma cuenta comparten el contador de intentos")
    void shouldCountUsernameAndEmailAgainstSameAccount() {
        when(usuarioDAO.findIdByIdentificador("admin")).thenReturn(Optional.of(1));
        when(usuarioDAO.findIdByIdentificador("admin@hotel.com")).thenReturn(Optional.of(1));
        when(usuarioDAO.validarCredenciales(anyString(), anyString())).thenReturn(Optional.empty());

        for (int i = 0; i < 3; i++) {
            assertNull(authService.autenticar("admin", "wrong"));
        }
        for (int i = 0; i < 2; i++) {
            assertNull(authService.autenticar("admin@hotel.com", "wrong"));
        }

        assertThrows(IllegalStateException.class, () -> authService.autenticar("admin@hotel.com", "wrong"));
        assertThrows(IllegalStateException.class, () -> authService.autenticar("admin", "wrong"));
    }

    @Test
    @DisplayName("Cerrar sesion no falla aunque la bitacora no pueda registrarse por una caida de la base de datos")
    void shouldAllowLogoutEvenWhenAuditCannotBeStored() {
        UsuarioDTO user = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.pe", "ACTIVO");
        doThrow(new DataAccessException("Error al persistir evento de auditoria", new SQLException("down")))
                .when(auditoriaDAO).registrarEvento(any());

        assertDoesNotThrow(() -> authService.registrarLogout(user));
    }
}
