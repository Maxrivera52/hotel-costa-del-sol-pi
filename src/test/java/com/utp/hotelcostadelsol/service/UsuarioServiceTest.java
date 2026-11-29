package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias TDD para UsuarioService (CU09 / RF12 / RN09).
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private IUsuarioDAO usuarioDAO;

    @Mock
    private IReservaDAO reservaDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        usuarioService = new UsuarioService(usuarioDAO, reservaDAO, auditoriaDAO);
    }

    @Test
    @DisplayName("Debe crear usuario con rol asignado por administrador y registrar auditoria")
    void shouldCreateUserWithRole() {
        when(usuarioDAO.existsByEmail("recep2@hotel.com", null)).thenReturn(false);
        when(usuarioDAO.existsByUsername("recep2", null)).thenReturn(false);
        when(usuarioDAO.existsByDocumento("70998877", null)).thenReturn(false);
        when(usuarioDAO.crearUsuarioConRol(any(UsuarioDTO.class), anyString())).thenAnswer(inv -> {
            UsuarioDTO u = inv.getArgument(0);
            u.setIdUsuario(10);
            return u;
        });

        UsuarioDTO creado = usuarioService.crearUsuario(
                "Carlos Valencia", "DNI", "70998877", "recep2@hotel.com", "999111222",
                "recep2", "clave123", Rol.ROLE_RECEPCION, 1
        );

        assertEquals(10, creado.getIdUsuario());
        assertEquals(Rol.ROLE_RECEPCION.getCodigo(), creado.getRolCodigo());
        verify(auditoriaDAO).registrarEvento(any());
    }

    @Test
    @DisplayName("Debe exigir motivo obligatorio al corregir datos de cliente y conservar su rol")
    void shouldRequireReasonWhenCorrectingClientAndKeepRole() {
        assertThrows(IllegalArgumentException.class, () -> usuarioService.corregirDatosCliente(
                3, "Joel Cori", "DNI", "70334455", "joel@correo.com", "987654323", "   ", 1
        ));

        UsuarioDTO actual = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.com", "ACTIVO");
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(actual));
        when(usuarioDAO.existsByEmail(anyString(), eq(3))).thenReturn(false);
        when(usuarioDAO.existsByDocumento(anyString(), eq(3))).thenReturn(false);
        when(usuarioDAO.actualizarPerfil(any(UsuarioDTO.class))).thenReturn(true);

        UsuarioDTO corregido = usuarioService.corregirDatosCliente(
                3, "Joel Vicente Cori", "DNI", "70334455", "joel@correo.com", "987654323",
                "Correccion de segundo nombre segun DNI", 1
        );

        assertEquals("Joel Vicente Cori", corregido.getNombreCompleto());
        assertEquals("ROLE_CLIENTE", corregido.getRolCodigo());
        verify(auditoriaDAO).registrarEvento(any());
    }

    @Test
    @DisplayName("Debe impedir que el administrador desactive su propia cuenta en sesion")
    void shouldPreventAdminSelfDeactivation() {
        assertThrows(IllegalStateException.class, () -> usuarioService.cambiarEstadoCuenta(
                1, "INACTIVO", "Prueba de desactivacion", 1
        ));

        UsuarioDTO cliente = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori", "joel@correo.com", "ACTIVO");
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(cliente));
        when(usuarioDAO.actualizarEstadoUsuario(3, "INACTIVO")).thenReturn(true);

        assertTrue(usuarioService.cambiarEstadoCuenta(3, "INACTIVO", "Solicitud de baja", 1));
    }

    @Test
    @DisplayName("Debe consultar historial de reservas del cliente ordenado por fecha de creacion descendente")
    void shouldQueryClientReservationHistoryOrderedDesc() {
        ReservaDTO r1 = new ReservaDTO(1, "WYN-1", 3, "Joel", 1, "Simple", null, "Sin asignar",
                LocalDate.now(), LocalDate.now().plusDays(1), 1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"), "FINALIZADA", "WEB", "");
        r1.setFechaCreacion(LocalDateTime.now().minusDays(5));

        ReservaDTO r2 = new ReservaDTO(2, "WYN-2", 3, "Joel", 2, "Deluxe", null, "Sin asignar",
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), 2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"), "PENDIENTE", "WEB", "");
        r2.setFechaCreacion(LocalDateTime.now());

        ReservaDTO ajena = new ReservaDTO(3, "WYN-3", 4, "Otro", 2, "Deluxe", null, "Sin asignar",
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), 2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"), "PENDIENTE", "WEB", "");

        when(reservaDAO.findAll()).thenReturn(List.of(r1, ajena, r2));

        List<ReservaDTO> historial = usuarioService.consultarHistorialReservasCliente(3);
        assertEquals(2, historial.size());
        assertEquals("WYN-2", historial.get(0).getCodigoReserva());
        assertEquals("WYN-1", historial.get(1).getCodigoReserva());
    }
}
