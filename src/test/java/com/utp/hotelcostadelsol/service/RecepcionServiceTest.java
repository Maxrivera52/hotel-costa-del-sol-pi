package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.config.TransactionRunner;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IEstanciaDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHuespedEstanciaDAO;
import com.utp.hotelcostadelsol.dao.IPagoDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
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
 * Pruebas unitarias TDD para RecepcionService (Pagos, Saldos, Check-in con acompanantes y Check-out).
 */
@ExtendWith(MockitoExtension.class)
class RecepcionServiceTest {

    @Mock
    private IReservaDAO reservaDAO;

    @Mock
    private IHabitacionDAO habitacionDAO;

    @Mock
    private IEstanciaDAO estanciaDAO;

    @Mock
    private IPagoDAO pagoDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    @Mock
    private IHuespedEstanciaDAO huespedEstanciaDAO;

    private RecepcionService recepcionService;

    @BeforeEach
    void setUp() {
        recepcionService = new RecepcionService(
                reservaDAO, habitacionDAO, estanciaDAO, pagoDAO, auditoriaDAO,
                huespedEstanciaDAO, TransactionRunner::directExecute
        );
    }

    @Test
    @DisplayName("Debe verificar pago y cambiar reserva de PENDIENTE a CONFIRMADA")
    void shouldVerifyPaymentAndConfirmReservation() {
        ReservaDTO reserva = new ReservaDTO(4, "WYN-2026-X501JK", 3, "Joel Cori", 5, "Suite",
                null, "Sin asignar", LocalDate.now(), LocalDate.now().plusDays(2),
                2, new BigDecimal("1100.00"), BigDecimal.ZERO, new BigDecimal("1100.00"),
                "PENDIENTE", "WEB", "");
        when(reservaDAO.findById(4)).thenReturn(Optional.of(reserva));
        when(pagoDAO.existeNumeroOperacion("OP-123")).thenReturn(false);
        when(pagoDAO.save(any(PagoDTO.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pagoDAO.sumarPagosVerificados(4)).thenReturn(new BigDecimal("1100.00"));
        when(estanciaDAO.findByReserva(4)).thenReturn(Optional.empty());

        PagoDTO pago = recepcionService.verificarPago(4, new BigDecimal("1100.00"), "TARJETA_CREDITO", "OP-123", null, 2);

        assertEquals("VERIFICADO", pago.getEstadoPago());
        verify(reservaDAO).updateEstado(4, "CONFIRMADA");
        verify(auditoriaDAO).registrarEvento(any());
    }

    @Test
    @DisplayName("Debe rechazar pago sobre reserva CANCELADA o con numero de operacion duplicado")
    void shouldRejectPaymentOnCancelledReservationOrDuplicateOperation() {
        ReservaDTO cancelada = new ReservaDTO(9, "WYN-2026-CAN999", 3, "Joel Cori", 1, "Simple",
                null, "Sin asignar", LocalDate.now(), LocalDate.now().plusDays(1),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "CANCELADA", "WEB", "");
        when(reservaDAO.findById(9)).thenReturn(Optional.of(cancelada));

        assertThrows(IllegalStateException.class,
                () -> recepcionService.verificarPago(9, new BigDecimal("120.00"), "EFECTIVO_VENTANILLA", "OP-999", null, 2));

        ReservaDTO pendiente = new ReservaDTO(10, "WYN-2026-PEN100", 3, "Joel Cori", 1, "Simple",
                null, "Sin asignar", LocalDate.now(), LocalDate.now().plusDays(1),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "PENDIENTE", "WEB", "");
        when(reservaDAO.findById(10)).thenReturn(Optional.of(pendiente));
        when(pagoDAO.existeNumeroOperacion("OP-DUP")).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> recepcionService.verificarPago(10, new BigDecimal("120.00"), "YAPE_PLIN", "OP-DUP", null, 2));
        verify(pagoDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe calcular saldo pendiente exacto considerando consumos adicionales y pagos")
    void shouldCalculatePendingBalanceCorrectly() {
        ReservaDTO reserva = new ReservaDTO(1, "WYN-2026-A102BC", 3, "Joel Cori", 1, "Simple",
                2, "102", LocalDate.now(), LocalDate.now().plusDays(2),
                1, new BigDecimal("240.00"), BigDecimal.ZERO, new BigDecimal("240.00"),
                "CHECK_IN", "WEB", "");
        EstanciaDTO estancia = new EstanciaDTO(1, 1, "WYN-2026-A102BC", "Joel Cori", "102",
                LocalDateTime.now(), null, "KEY-102", new BigDecimal("45.50"), "");

        when(reservaDAO.findById(1)).thenReturn(Optional.of(reserva));
        when(estanciaDAO.findByReserva(1)).thenReturn(Optional.of(estancia));
        when(pagoDAO.sumarPagosVerificados(1)).thenReturn(new BigDecimal("200.00"));

        BigDecimal saldo = recepcionService.calcularSaldoPendiente(1);
        assertEquals(new BigDecimal("85.50"), saldo);
    }

    @Test
    @DisplayName("Debe registrar Check-in ocupando la habitacion, entregando llave RFID y guardando acompanantes")
    void shouldRegisterCheckinWithCompanionsAndOccupyRoom() {
        ReservaDTO reserva = new ReservaDTO(3, "WYN-2026-P201GH", 3, "Joel Cori", 2, "Matrimonial",
                3, "201", LocalDate.now(), LocalDate.now().plusDays(2),
                2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                "CONFIRMADA", "WEB", "");
        HabitacionDTO hab = new HabitacionDTO(3, 2, "201", 2, "Matrimonial", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(reservaDAO.findById(3)).thenReturn(Optional.of(reserva));
        when(habitacionDAO.findById(3)).thenReturn(Optional.of(hab));
        when(reservaDAO.existeSolapamientoHabitacion(eq(3), any(), any(), eq(3))).thenReturn(false);
        when(estanciaDAO.save(any(EstanciaDTO.class))).thenAnswer(inv -> {
            EstanciaDTO e = inv.getArgument(0);
            e.setIdEstancia(12);
            return e;
        });

        HuespedEstanciaDTO acomp = new HuespedEstanciaDTO(null, null, "Maria Ramos", "DNI", "45678912", false);
        EstanciaDTO estancia = recepcionService.registrarCheckin(3, 3, "key-rfid-201", 2, List.of(acomp));

        assertEquals("KEY-RFID-201", estancia.getLlaveAsignada());
        verify(habitacionDAO).updateEstado(3, "OCUPADA");
        verify(reservaDAO).updateEstado(3, "CHECK_IN");
        verify(huespedEstanciaDAO, times(2)).save(any(HuespedEstanciaDTO.class));
    }

    @Test
    @DisplayName("Debe impedir Check-in de reserva PENDIENTE o habitacion OCUPADA")
    void shouldRejectCheckinOnPendingReservationOrOccupiedRoom() {
        ReservaDTO pendiente = new ReservaDTO(4, "WYN-2026-X501JK", 3, "Joel Cori", 5, "Suite",
                null, "Sin asignar", LocalDate.now(), LocalDate.now().plusDays(2),
                2, new BigDecimal("1100.00"), BigDecimal.ZERO, new BigDecimal("1100.00"),
                "PENDIENTE", "WEB", "");
        when(reservaDAO.findById(4)).thenReturn(Optional.of(pendiente));

        assertThrows(IllegalStateException.class,
                () -> recepcionService.registrarCheckin(4, 3, "KEY-1", 2));

        ReservaDTO confirmada = new ReservaDTO(3, "WYN-2026-P201GH", 3, "Joel Cori", 2, "Matrimonial",
                3, "201", LocalDate.now(), LocalDate.now().plusDays(2),
                2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                "CONFIRMADA", "WEB", "");
        HabitacionDTO ocupada = new HabitacionDTO(3, 2, "201", 2, "Matrimonial", "OCUPADA", new BigDecimal("180.00"), "");
        when(reservaDAO.findById(3)).thenReturn(Optional.of(confirmada));
        when(habitacionDAO.findById(3)).thenReturn(Optional.of(ocupada));

        assertThrows(IllegalStateException.class,
                () -> recepcionService.registrarCheckin(3, 3, "KEY-201", 2));
    }

    @Test
    @DisplayName("Debe registrar Check-out liberando la habitacion a DISPONIBLE y rechazar estados distintos a CHECK_IN")
    void shouldRegisterCheckoutAndRejectInvalidStates() {
        ReservaDTO reserva = new ReservaDTO(1, "WYN-2026-A102BC", 3, "Joel Cori", 1, "Simple",
                2, "102", LocalDate.now().minusDays(1), LocalDate.now(),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "CHECK_IN", "WEB", "");
        when(reservaDAO.findById(1)).thenReturn(Optional.of(reserva));
        when(reservaDAO.updateEstado(1, "FINALIZADA")).thenReturn(true);
        when(pagoDAO.sumarPagosVerificados(1)).thenReturn(new BigDecimal("120.00"));
        when(estanciaDAO.findByReserva(1)).thenReturn(Optional.empty());

        boolean ok = recepcionService.registrarCheckout(1, new BigDecimal("45.00"), "Todo conforme", 2);

        assertTrue(ok);
        verify(habitacionDAO).updateEstado(2, "DISPONIBLE");
        verify(reservaDAO).updateEstado(1, "FINALIZADA");

        ReservaDTO confirmada = new ReservaDTO(2, "WYN-2026-C202", 3, "Joel Cori", 1, "Simple",
                2, "102", LocalDate.now(), LocalDate.now().plusDays(1),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "CONFIRMADA", "WEB", "");
        when(reservaDAO.findById(2)).thenReturn(Optional.of(confirmada));
        assertThrows(IllegalStateException.class,
                () -> recepcionService.registrarCheckout(2, BigDecimal.ZERO, "Salida", 2));
    }
}
