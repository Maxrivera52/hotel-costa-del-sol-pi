package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IConsultaContactoDAO;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.ConsultaContactoDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias TDD para ContactoService validando registro, correo, fechas y atencion de solicitudes.
 */
@ExtendWith(MockitoExtension.class)
class ContactoServiceTest {

    @Mock
    private IConsultaContactoDAO consultaContactoDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    private ContactoService contactoService;

    @BeforeEach
    void setUp() {
        contactoService = new ContactoService(consultaContactoDAO, auditoriaDAO);
    }

    @Test
    @DisplayName("Debe registrar consulta valida con estado PENDIENTE y auditar el evento")
    void shouldRegisterValidContactInquiryAndAudit() {
        when(consultaContactoDAO.save(any(ConsultaContactoDTO.class))).thenAnswer(inv -> {
            ConsultaContactoDTO dto = inv.getArgument(0);
            dto.setIdConsulta(7);
            return dto;
        });

        ConsultaContactoDTO req = new ConsultaContactoDTO();
        req.setNombreCompleto("  Lucia Fernandez  ");
        req.setEmail("LUCIA@Ejemplo.COM");
        req.setTelefono("987111222");
        req.setIdTipoHabitacion(2);
        req.setFechaCheckin(LocalDate.now().plusDays(5));
        req.setFechaCheckout(LocalDate.now().plusDays(8));
        req.setNumeroHuespedes(2);
        req.setMensaje("Solicitud de cuna adicional.");

        ConsultaContactoDTO guardada = contactoService.registrarConsulta(req);

        assertEquals(7, guardada.getIdConsulta());
        assertEquals("Lucia Fernandez", guardada.getNombreCompleto());
        assertEquals("lucia@ejemplo.com", guardada.getEmail());
        assertEquals("PENDIENTE", guardada.getEstado());

        ArgumentCaptor<AuditoriaDTO> auditCap = ArgumentCaptor.forClass(AuditoriaDTO.class);
        verify(auditoriaDAO, times(1)).registrarEvento(auditCap.capture());
        assertEquals("CONTACTO", auditCap.getValue().getModulo());
        assertEquals("REGISTRAR_CONTACTO", auditCap.getValue().getAccion());
    }

    @Test
    @DisplayName("Debe rechazar correo invalido, nombre/telefono vacio o rango de fechas incoherente")
    void shouldRejectInvalidContactInputs() {
        ConsultaContactoDTO sinEmailValido = new ConsultaContactoDTO();
        sinEmailValido.setNombreCompleto("Pedro");
        sinEmailValido.setEmail("correo-sin-arroba");
        sinEmailValido.setTelefono("999888777");
        assertThrows(IllegalArgumentException.class, () -> contactoService.registrarConsulta(sinEmailValido));

        ConsultaContactoDTO sinNombre = new ConsultaContactoDTO();
        sinNombre.setNombreCompleto("   ");
        sinNombre.setEmail("pedro@test.com");
        sinNombre.setTelefono("999888777");
        assertThrows(IllegalArgumentException.class, () -> contactoService.registrarConsulta(sinNombre));

        ConsultaContactoDTO fechaMala = new ConsultaContactoDTO();
        fechaMala.setNombreCompleto("Pedro");
        fechaMala.setEmail("pedro@test.com");
        fechaMala.setTelefono("999888777");
        fechaMala.setFechaCheckin(LocalDate.now().plusDays(10));
        fechaMala.setFechaCheckout(LocalDate.now().plusDays(8));
        assertThrows(IllegalArgumentException.class, () -> contactoService.registrarConsulta(fechaMala));

        verify(consultaContactoDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe marcar consulta como ATENDIDA y registrar auditoria operativa")
    void shouldMarkInquiryAsAttendedAndAudit() {
        when(consultaContactoDAO.updateEstado(5, "ATENDIDA")).thenReturn(true);

        boolean ok = contactoService.marcarAtendida(5, 2);

        assertTrue(ok);
        verify(auditoriaDAO, times(1)).registrarEvento(argThat(a ->
                "CONTACTO".equals(a.getModulo()) && "ATENDER_CONTACTO".equals(a.getAccion()) && Integer.valueOf(2).equals(a.getIdUsuario())));
    }
}
