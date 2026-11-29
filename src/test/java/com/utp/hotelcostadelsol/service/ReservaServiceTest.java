package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.config.TransactionRunner;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IBloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IPaqueteDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.IReservaServicioDetalleDAO;
import com.utp.hotelcostadelsol.dao.IServicioAdicionalDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.dto.CotizacionDTO;
import com.utp.hotelcostadelsol.model.dto.DisponibilidadDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaServicioDetalleDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.mockito.InOrder;

/**
 * Pruebas unitarias TDD para ReservaService validando cotizaciones, solapamientos,
 * capacidad maxima, fechas pasadas, idempotencia y buscador de disponibilidad.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    @Mock
    private IReservaDAO reservaDAO;

    @Mock
    private ITipoHabitacionDAO tipoHabitacionDAO;

    @Mock
    private IHabitacionDAO habitacionDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    @Mock
    private IBloqueoHabitacionDAO bloqueoHabitacionDAO;

    private ReservaService reservaService;

    @BeforeEach
    void setUp() {
        reservaService = new ReservaService(
                reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                bloqueoHabitacionDAO, TransactionRunner::directExecute
        );
    }

    @Test
    @DisplayName("Debe calcular cotizacion correctamente por cantidad de noches y servicios extra")
    void shouldCalculateQuotationCorrectly() {
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "matrimonial", "Habitacion Matrimonial Deluxe",
                "King Size", new BigDecimal("180.00"), 2);
        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));

        LocalDate checkin = LocalDate.now().plusDays(10);
        LocalDate checkout = LocalDate.now().plusDays(13);

        CotizacionDTO cot = reservaService.calcularCotizacion(2, checkin, checkout, new BigDecimal("50.00"));

        assertEquals(3L, cot.getNoches());
        assertEquals(new BigDecimal("540.00"), cot.getSubtotalAlojamiento());
        assertEquals(new BigDecimal("590.00"), cot.getMontoTotal());
    }

    @Test
    @DisplayName("Debe rechazar fechas invalidas donde checkout no es posterior a checkin")
    void shouldRejectInvalidDateRange() {
        LocalDate checkin = LocalDate.now().plusDays(15);
        LocalDate checkout = LocalDate.now().plusDays(12);

        assertThrows(IllegalArgumentException.class,
                () -> reservaService.calcularCotizacion(1, checkin, checkout, BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Debe crear reserva generando codigo WYN-2026-XXXXXX con Apache Commons y registrar auditoria")
    void shouldCreateReservationAndGenerateCode() {
        TipoHabitacionDTO suite = new TipoHabitacionDTO(4, "suite_jr", "Suite Junior", "VIP", new BigDecimal("320.00"), 2);
        HabitacionDTO hab402 = new HabitacionDTO(8, 4, "402", 4, "Suite Junior", "DISPONIBLE", new BigDecimal("320.00"), "");
        when(tipoHabitacionDAO.findById(4)).thenReturn(Optional.of(suite));
        when(habitacionDAO.findByFiltro("", 4)).thenReturn(List.of(hab402));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(4), any(), any(), isNull())).thenReturn(0);
        when(reservaDAO.save(any(ReservaDTO.class))).thenAnswer(inv -> {
            ReservaDTO arg = inv.getArgument(0);
            arg.setIdReserva(10);
            return arg;
        });

        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setNombreCliente("Joel Cori");
        nueva.setIdTipoHabitacion(4);
        nueva.setNumeroHuespedes(2);
        nueva.setFechaCheckin(LocalDate.now().plusDays(1));
        nueva.setFechaCheckout(LocalDate.now().plusDays(3));

        ReservaDTO creada = reservaService.crearReserva(nueva);

        assertNotNull(creada.getCodigoReserva());
        assertTrue(creada.getCodigoReserva().startsWith("WYN-2026-"));
        assertEquals(new BigDecimal("640.00"), creada.getMontoTotal());
        verify(auditoriaDAO, times(1)).registrarEvento(any());
    }

    @Test
    @DisplayName("Debe rechazar solapamiento de fechas para la misma habitacion fisica")
    void shouldRejectOverlappingRoomReservation() {
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "matrimonial", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO hab201 = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));
        when(habitacionDAO.findById(3)).thenReturn(Optional.of(hab201));
        when(reservaDAO.existeSolapamientoHabitacion(eq(3), any(), any(), isNull())).thenReturn(true);

        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setIdTipoHabitacion(2);
        nueva.setIdHabitacion(3);
        nueva.setNumeroHuespedes(2);
        nueva.setFechaCheckin(LocalDate.now().plusDays(2));
        nueva.setFechaCheckout(LocalDate.now().plusDays(4));

        assertThrows(IllegalStateException.class, () -> reservaService.crearReserva(nueva));
        verify(reservaDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe rechazar reserva por categoria cuando no hay cupo disponible en las fechas")
    void shouldRejectWhenCategoryHasNoFreeRoomsInDateRange() {
        TipoHabitacionDTO simple = new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1);
        HabitacionDTO hab101 = new HabitacionDTO(1, 1, "101", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");

        when(tipoHabitacionDAO.findById(1)).thenReturn(Optional.of(simple));
        when(habitacionDAO.findByFiltro("", 1)).thenReturn(List.of(hab101));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(1), any(), any(), isNull())).thenReturn(1);

        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setIdTipoHabitacion(1);
        nueva.setNumeroHuespedes(1);
        nueva.setFechaCheckin(LocalDate.now().plusDays(1));
        nueva.setFechaCheckout(LocalDate.now().plusDays(2));

        assertThrows(IllegalStateException.class, () -> reservaService.crearReserva(nueva));
    }

    @Test
    @DisplayName("Debe rechazar exceso de capacidad maxima y fechas pasadas")
    void shouldRejectCapacityOverflowAndPastCheckin() {
        ReservaDTO pasada = new ReservaDTO();
        pasada.setIdCliente(3);
        pasada.setIdTipoHabitacion(1);
        pasada.setNumeroHuespedes(1);
        pasada.setFechaCheckin(LocalDate.now().minusDays(1));
        pasada.setFechaCheckout(LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> reservaService.crearReserva(pasada));

        TipoHabitacionDTO simple = new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1);
        when(tipoHabitacionDAO.findById(1)).thenReturn(Optional.of(simple));

        ReservaDTO exceso = new ReservaDTO();
        exceso.setIdCliente(3);
        exceso.setIdTipoHabitacion(1);
        exceso.setNumeroHuespedes(3);
        exceso.setFechaCheckin(LocalDate.now().plusDays(1));
        exceso.setFechaCheckout(LocalDate.now().plusDays(2));
        assertThrows(IllegalArgumentException.class, () -> reservaService.crearReserva(exceso));
    }

    @Test
    @DisplayName("Debe respetar clave idempotente y devolver reserva existente sin duplicar")
    void shouldReturnExistingReservationForIdempotentKey() {
        ReservaDTO existente = new ReservaDTO();
        existente.setIdReserva(55);
        existente.setCodigoReserva("WYN-2026-IDEMP1");
        existente.setClaveIdempotencia("key-abc-123");

        when(reservaDAO.findByClaveIdempotencia("key-abc-123")).thenReturn(Optional.of(existente));

        ReservaDTO reintento = new ReservaDTO();
        reintento.setIdCliente(3);
        reintento.setIdTipoHabitacion(1);
        reintento.setNumeroHuespedes(1);
        reintento.setFechaCheckin(LocalDate.now().plusDays(1));
        reintento.setFechaCheckout(LocalDate.now().plusDays(2));
        reintento.setClaveIdempotencia("key-abc-123");

        ReservaDTO res = reservaService.crearReserva(reintento);
        assertEquals("WYN-2026-IDEMP1", res.getCodigoReserva());
        verify(reservaDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe consultar disponibilidad filtrando por capacidad, mantenimiento y solapamientos")
    void shouldConsultAvailabilityByDatesAndGuests() {
        TipoHabitacionDTO simple = new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1);
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "deluxe", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO h101 = new HabitacionDTO(1, 1, "101", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");
        HabitacionDTO h201 = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");
        HabitacionDTO h202 = new HabitacionDTO(4, 2, "202", 2, "Deluxe", "MANTENIMIENTO", new BigDecimal("180.00"), "");

        when(tipoHabitacionDAO.findAll()).thenReturn(List.of(simple, deluxe));
        when(habitacionDAO.findAll()).thenReturn(List.of(h101, h201, h202));
        when(reservaDAO.findHabitacionesOcupadasEnRango(any(), any())).thenReturn(List.of());
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(2), any(), any(), isNull())).thenReturn(0);

        List<DisponibilidadDTO> resultados = reservaService.consultarDisponibilidad(
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(5), 2);

        assertEquals(1, resultados.size());
        assertEquals("201", resultados.get(0).getNumeroHabitacion());
        assertEquals(3L, resultados.get(0).getNoches());
        assertEquals(new BigDecimal("540.00"), resultados.get(0).getImporteTotal());
    }

    @Test
    @DisplayName("Debe modificar reserva PENDIENTE recalculando tarifa y rechazando reservas en CHECK_IN")
    void shouldModifyPendingReservationAndRejectCheckedIn() {
        ReservaDTO actual = new ReservaDTO(12, "WYN-2026-MOD12", 3, "Joel Cori",
                1, "Simple", null, "Sin asignar",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "PENDIENTE", "WEB", "");
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "deluxe", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO h201 = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(reservaDAO.findById(12)).thenReturn(Optional.of(actual));
        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));
        when(habitacionDAO.findByFiltro("", 2)).thenReturn(List.of(h201));
        when(bloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango(any(), any())).thenReturn(List.of());
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(2), any(), any(), eq(12))).thenReturn(0);
        when(reservaDAO.updateReserva(any(ReservaDTO.class))).thenReturn(true);

        ReservaDTO modificada = reservaService.modificarReserva(
                12, 2, null, LocalDate.now().plusDays(3), LocalDate.now().plusDays(6),
                2, new BigDecimal("40.00"), true, "Cambio de fechas", 2, true
        );

        assertEquals(new BigDecimal("580.00"), modificada.getMontoTotal());
        verify(auditoriaDAO).registrarEvento(any());

        ReservaDTO enCheckin = new ReservaDTO(13, "WYN-2026-CHK13", 3, "Joel Cori",
                1, "Simple", 2, "102", LocalDate.now(), LocalDate.now().plusDays(1),
                1, new BigDecimal("120.00"), BigDecimal.ZERO, new BigDecimal("120.00"),
                "CHECK_IN", "WEB", "");
        when(reservaDAO.findById(13)).thenReturn(Optional.of(enCheckin));

        assertThrows(IllegalStateException.class, () -> reservaService.modificarReserva(
                13, 2, null, LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                1, BigDecimal.ZERO, false, "", 3, false
        ));
    }

    @Test
    @DisplayName("Debe rechazar reserva sobre habitacion con bloqueo programado en las fechas")
    void shouldRejectReservationOnBlockedRoom() {
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "deluxe", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO hab202 = new HabitacionDTO(4, 2, "202", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));
        when(habitacionDAO.findById(4)).thenReturn(Optional.of(hab202));
        when(bloqueoHabitacionDAO.existeBloqueoEnRango(eq(4), any(), any())).thenReturn(true);

        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setIdTipoHabitacion(2);
        nueva.setIdHabitacion(4);
        nueva.setNumeroHuespedes(2);
        nueva.setFechaCheckin(LocalDate.now().plusDays(10));
        nueva.setFechaCheckout(LocalDate.now().plusDays(12));

        assertThrows(IllegalStateException.class, () -> reservaService.crearReserva(nueva));
    }

    @Test
    @DisplayName("Debe calcular y crear reserva combinando paquete especial, servicios adicionales del catalogo y alojamiento")
    void shouldCreateReservationWithPackageAndAdditionalServices() {
        IPaqueteDAO mockPaqueteDAO = mock(IPaqueteDAO.class);
        IServicioAdicionalDAO mockServicioDAO = mock(IServicioAdicionalDAO.class);
        IReservaServicioDetalleDAO mockDetalleDAO = mock(IReservaServicioDetalleDAO.class);

        ReservaService fullService = new ReservaService(
                reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                bloqueoHabitacionDAO, mockPaqueteDAO, mockServicioDAO, mockDetalleDAO,
                TransactionRunner::directExecute
        );

        TipoHabitacionDTO suite = new TipoHabitacionDTO(4, "suite_jr", "Suite Junior", "VIP", new BigDecimal("320.00"), 2);
        HabitacionDTO hab402 = new HabitacionDTO(8, 4, "402", 4, "Suite Junior", "DISPONIBLE", new BigDecimal("320.00"), "");
        PaqueteDTO paqMatrimonial = new PaqueteDTO(1, "matrimonial", "Paquete Matrimonial", "Romántico",
                new BigDecimal("850.00"), "Desde S/. 850", "Desc", "Nota", "img.jpg", true, List.of());
        ServicioAdicionalDTO srvSpa = new ServicioAdicionalDTO(2, "spa", "Spa & Bienestar",
                "Masaje", new BigDecimal("150.00"), "sesión", "spa.png", true);
        ServicioAdicionalDTO srvTraslado = new ServicioAdicionalDTO(6, "traslado_aeropuerto", "Traslado al aeropuerto",
                "Transporte", new BigDecimal("65.00"), "viaje", "traslado.png", true);

        when(tipoHabitacionDAO.findById(4)).thenReturn(Optional.of(suite));
        when(habitacionDAO.findByFiltro("", 4)).thenReturn(List.of(hab402));
        when(bloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango(any(), any())).thenReturn(List.of());
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(4), any(), any(), isNull())).thenReturn(0);
        when(mockPaqueteDAO.findById(1)).thenReturn(Optional.of(paqMatrimonial));
        when(mockServicioDAO.findById(2)).thenReturn(Optional.of(srvSpa));
        when(mockServicioDAO.findById(6)).thenReturn(Optional.of(srvTraslado));
        when(reservaDAO.save(any(ReservaDTO.class))).thenAnswer(inv -> {
            ReservaDTO r = inv.getArgument(0);
            r.setIdReserva(99);
            return r;
        });
        when(mockDetalleDAO.save(any(ReservaServicioDetalleDTO.class))).thenAnswer(inv -> inv.getArgument(0));

        BigDecimal extrasCalculados = fullService.calcularCargoExtrasCatalogo(1, List.of(2, 6), new BigDecimal("20.00"));
        assertEquals(new BigDecimal("1085.00"), extrasCalculados);

        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setNombreCliente("Joel Cori");
        nueva.setIdTipoHabitacion(4);
        nueva.setIdPaquete(1);
        nueva.setNumeroHuespedes(2);
        nueva.setFechaCheckin(LocalDate.now().plusDays(1));
        nueva.setFechaCheckout(LocalDate.now().plusDays(3));
        nueva.setPrecioServiciosExtra(new BigDecimal("20.00"));

        ReservaDTO guardada = fullService.crearReservaConServicios(nueva, List.of(2, 6));

        assertEquals(new BigDecimal("640.00"), guardada.getPrecioAlojamiento());
        assertEquals(new BigDecimal("1085.00"), guardada.getPrecioServiciosExtra());
        assertEquals(new BigDecimal("1725.00"), guardada.getMontoTotal());
        assertEquals("Paquete Matrimonial", guardada.getTituloPaquete());
        verify(mockDetalleDAO, times(2)).save(any(ReservaServicioDetalleDTO.class));
        verify(auditoriaDAO, times(1)).registrarEvento(any());
    }

    private ReservaDTO nuevaReserva(int idTipo, Integer idHabitacion, int huespedes) {
        ReservaDTO nueva = new ReservaDTO();
        nueva.setIdCliente(3);
        nueva.setNombreCliente("Joel Cori");
        nueva.setIdTipoHabitacion(idTipo);
        nueva.setIdHabitacion(idHabitacion);
        nueva.setNumeroHuespedes(huespedes);
        nueva.setFechaCheckin(LocalDate.now().plusDays(4));
        nueva.setFechaCheckout(LocalDate.now().plusDays(6));
        return nueva;
    }

    @Test
    @DisplayName("Debe rechazar la reserva de una habitacion concreta cuando la categoria ya esta completa con reservas sin habitacion asignada")
    void shouldRejectRoomBookingWhenCategoryIsFullWithUnassignedReservations() {
        TipoHabitacionDTO presidencial = new TipoHabitacionDTO(5, "suite_pres", "Suite Presidencial", "VIP", new BigDecimal("550.00"), 4);
        HabitacionDTO hab501 = new HabitacionDTO(9, 5, "501", 5, "Suite Presidencial", "DISPONIBLE", new BigDecimal("550.00"), "");

        when(tipoHabitacionDAO.findById(5)).thenReturn(Optional.of(presidencial));
        when(habitacionDAO.findById(9)).thenReturn(Optional.of(hab501));
        when(habitacionDAO.findByFiltro("", 5)).thenReturn(List.of(hab501));
        // La unica suite ya esta comprometida por una reserva web sin habitacion asignada
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(5), any(), any(), isNull())).thenReturn(1);

        assertThrows(IllegalStateException.class, () -> reservaService.crearReserva(nuevaReserva(5, 9, 2)));
        verify(reservaDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe rechazar una habitacion que no pertenece a la categoria reservada")
    void shouldRejectRoomOfDifferentCategory() {
        TipoHabitacionDTO presidencial = new TipoHabitacionDTO(5, "suite_pres", "Suite Presidencial", "VIP", new BigDecimal("550.00"), 4);
        HabitacionDTO hab101 = new HabitacionDTO(1, 1, "101", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");

        when(tipoHabitacionDAO.findById(5)).thenReturn(Optional.of(presidencial));
        when(habitacionDAO.findById(1)).thenReturn(Optional.of(hab101));

        assertThrows(IllegalArgumentException.class, () -> reservaService.crearReserva(nuevaReserva(5, 1, 2)));
        verify(reservaDAO, never()).save(any());
    }

    @Test
    @DisplayName("Debe bloquear la categoria antes de contar el cupo para que dos reservas simultaneas no pasen a la vez")
    void shouldLockCategoryBeforeCountingCapacity() {
        TipoHabitacionDTO suite = new TipoHabitacionDTO(4, "suite_jr", "Suite Junior", "VIP", new BigDecimal("320.00"), 2);
        HabitacionDTO hab402 = new HabitacionDTO(8, 4, "402", 4, "Suite Junior", "DISPONIBLE", new BigDecimal("320.00"), "");
        when(tipoHabitacionDAO.findById(4)).thenReturn(Optional.of(suite));
        when(habitacionDAO.findByFiltro("", 4)).thenReturn(List.of(hab402));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(4), any(), any(), isNull())).thenReturn(0);
        when(reservaDAO.save(any(ReservaDTO.class))).thenAnswer(inv -> inv.getArgument(0));

        reservaService.crearReserva(nuevaReserva(4, null, 2));

        InOrder orden = inOrder(reservaDAO);
        orden.verify(reservaDAO).bloquearTipoHabitacion(4);
        orden.verify(reservaDAO).contarReservasSolapadasPorTipo(eq(4), any(), any(), isNull());
        orden.verify(reservaDAO).save(any(ReservaDTO.class));
    }

    @Test
    @DisplayName("Debe exigir un cliente titular para registrar la reserva")
    void shouldRequireClientForReservation() {
        ReservaDTO sinCliente = nuevaReserva(4, null, 2);
        sinCliente.setIdCliente(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> reservaService.crearReserva(sinCliente));
        assertTrue(ex.getMessage().toLowerCase().contains("cliente"));
        verify(reservaDAO, never()).save(any());
    }

    @Test
    @DisplayName("Un cliente no puede reducir los cargos de paquete y servicios al modificar su reserva")
    void shouldKeepExtrasWhenClientModifies() {
        LocalDate checkin = LocalDate.now().plusDays(3);
        LocalDate checkout = LocalDate.now().plusDays(5);
        ReservaDTO actual = new ReservaDTO(20, "WYN-2026-PAQ020", 3, "Joel Cori",
                2, "Deluxe", null, "Sin asignar", checkin, checkout,
                2, new BigDecimal("360.00"), new BigDecimal("1000.00"), new BigDecimal("1360.00"),
                "PENDIENTE", "WEB", "");
        actual.setIdPaquete(1);
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "deluxe", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO h201 = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(reservaDAO.findById(20)).thenReturn(Optional.of(actual));
        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));
        when(habitacionDAO.findByFiltro("", 2)).thenReturn(List.of(h201));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(2), any(), any(), eq(20))).thenReturn(0);
        when(reservaDAO.updateReserva(any(ReservaDTO.class))).thenReturn(true);

        ReservaDTO modificada = reservaService.modificarReserva(
                20, 2, null, checkin, checkout, 2, BigDecimal.ZERO, false, "Sin extras por favor", 3, false);

        assertEquals(new BigDecimal("1000.00"), modificada.getPrecioServiciosExtra());
        assertEquals(new BigDecimal("1360.00"), modificada.getMontoTotal());
        assertEquals(1, modificada.getIdPaquete());
    }

    @Test
    @DisplayName("La habitacion asignada por recepcion se conserva cuando el cliente modifica su reserva sin cambiar de categoria")
    void shouldKeepAssignedRoomWhenClientModifies() {
        LocalDate checkin = LocalDate.now().plusDays(2);
        LocalDate checkout = LocalDate.now().plusDays(5);
        ReservaDTO actual = new ReservaDTO(21, "WYN-2026-P201GH", 3, "Joel Cori",
                2, "Deluxe", 3, "201", checkin, checkout,
                2, new BigDecimal("540.00"), BigDecimal.ZERO, new BigDecimal("540.00"),
                "CONFIRMADA", "WEB", "");
        TipoHabitacionDTO deluxe = new TipoHabitacionDTO(2, "deluxe", "Deluxe", "Desc", new BigDecimal("180.00"), 2);
        HabitacionDTO h201 = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");

        when(reservaDAO.findById(21)).thenReturn(Optional.of(actual));
        when(tipoHabitacionDAO.findById(2)).thenReturn(Optional.of(deluxe));
        when(habitacionDAO.findById(3)).thenReturn(Optional.of(h201));
        when(habitacionDAO.findByFiltro("", 2)).thenReturn(List.of(h201));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(2), any(), any(), eq(21))).thenReturn(0);
        when(reservaDAO.updateReserva(any(ReservaDTO.class))).thenReturn(true);

        ReservaDTO modificada = reservaService.modificarReserva(
                21, 2, null, checkin, checkout, 2, null, false, "Llegare tarde", 3, false);

        assertEquals(3, modificada.getIdHabitacion());
        assertEquals("201", modificada.getNumeroHabitacion());
    }

    @Test
    @DisplayName("El buscador de disponibilidad cotiza con la misma tarifa que cobra la reserva")
    void shouldQuoteAvailabilityWithTheRateChargedByTheReservation() {
        TipoHabitacionDTO suite = new TipoHabitacionDTO(4, "suite_jr", "Suite Junior", "VIP", new BigDecimal("320.00"), 2);
        // La habitacion tiene una tarifa propia distinta a la tarifa base de su categoria
        HabitacionDTO hab402 = new HabitacionDTO(8, 4, "402", 4, "Suite Junior", "DISPONIBLE", new BigDecimal("400.00"), "");
        LocalDate checkin = LocalDate.now().plusDays(2);
        LocalDate checkout = LocalDate.now().plusDays(4);

        when(tipoHabitacionDAO.findAll()).thenReturn(List.of(suite));
        when(tipoHabitacionDAO.findById(4)).thenReturn(Optional.of(suite));
        when(habitacionDAO.findAll()).thenReturn(List.of(hab402));

        List<DisponibilidadDTO> resultados = reservaService.consultarDisponibilidad(checkin, checkout, 2);
        CotizacionDTO cotizacion = reservaService.calcularCotizacion(4, checkin, checkout, BigDecimal.ZERO);

        assertEquals(1, resultados.size());
        assertEquals(cotizacion.getMontoTotal(), resultados.get(0).getImporteTotal());
        assertEquals(new BigDecimal("320.00"), resultados.get(0).getPrecioPorNoche());
    }

    @Test
    @DisplayName("Si el guardado falla, el extra manual del formulario no queda inflado para el reintento")
    void shouldRestoreManualExtrasWhenSaveFails() {
        IPaqueteDAO mockPaqueteDAO = mock(IPaqueteDAO.class);
        IServicioAdicionalDAO mockServicioDAO = mock(IServicioAdicionalDAO.class);
        IReservaServicioDetalleDAO mockDetalleDAO = mock(IReservaServicioDetalleDAO.class);
        ReservaService fullService = new ReservaService(
                reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                bloqueoHabitacionDAO, mockPaqueteDAO, mockServicioDAO, mockDetalleDAO,
                TransactionRunner::directExecute
        );
        TipoHabitacionDTO suite = new TipoHabitacionDTO(4, "suite_jr", "Suite Junior", "VIP", new BigDecimal("320.00"), 2);
        HabitacionDTO hab402 = new HabitacionDTO(8, 4, "402", 4, "Suite Junior", "DISPONIBLE", new BigDecimal("320.00"), "");
        PaqueteDTO paquete = new PaqueteDTO(1, "matrimonial", "Paquete Matrimonial", "Romántico",
                new BigDecimal("850.00"), "Desde S/. 850", "Desc", "Nota", "img.jpg", true, List.of());

        when(tipoHabitacionDAO.findById(4)).thenReturn(Optional.of(suite));
        when(habitacionDAO.findByFiltro("", 4)).thenReturn(List.of(hab402));
        when(reservaDAO.contarReservasSolapadasPorTipo(eq(4), any(), any(), isNull())).thenReturn(0);
        when(mockPaqueteDAO.findById(1)).thenReturn(Optional.of(paquete));
        when(reservaDAO.save(any(ReservaDTO.class))).thenThrow(new RuntimeException("Error al guardar la reserva en base de datos"));

        ReservaDTO nueva = nuevaReserva(4, null, 2);
        nueva.setIdPaquete(1);
        nueva.setPrecioServiciosExtra(new BigDecimal("20.00"));

        assertThrows(RuntimeException.class, () -> fullService.crearReservaConServicios(nueva, List.of()));

        assertEquals(new BigDecimal("20.00"), nueva.getPrecioServiciosExtra());
        assertNull(nueva.getCodigoReserva());
    }
}
