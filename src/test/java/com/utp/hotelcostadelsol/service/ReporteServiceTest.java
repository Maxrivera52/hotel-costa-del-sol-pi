package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IPagoDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias TDD para ReporteService (CU12 / RN09).
 */
@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock
    private IReservaDAO reservaDAO;

    @Mock
    private IHabitacionDAO habitacionDAO;

    @Mock
    private ITipoHabitacionDAO tipoHabitacionDAO;

    @Mock
    private IPagoDAO pagoDAO;

    private ReporteService reporteService;

    @BeforeEach
    void setUp() {
        reporteService = new ReporteService(reservaDAO, habitacionDAO, tipoHabitacionDAO, pagoDAO);
    }

    @Test
    @DisplayName("Debe calcular ocupacion porcentual y separar reservas de pagos verificados (RN09)")
    void shouldCalculateOccupancyAndSeparateBookingsFromPayments() {
        LocalDate ini = LocalDate.of(2026, 11, 1);
        LocalDate fin = LocalDate.of(2026, 11, 10); // 10 dias

        TipoHabitacionDTO simple = new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1);
        HabitacionDTO h101 = new HabitacionDTO(1, 1, "101", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");
        HabitacionDTO h102 = new HabitacionDTO(2, 1, "102", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");

        ReservaDTO activa = new ReservaDTO(1, "WYN-1", 3, "Joel", 1, "Simple", 1, "101",
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 6), // 5 noches
                1, new BigDecimal("600.00"), BigDecimal.ZERO, new BigDecimal("600.00"), "CONFIRMADA", "WEB", "");
        ReservaDTO cancelada = new ReservaDTO(2, "WYN-2", 3, "Joel", 1, "Simple", null, "Sin asignar",
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4),
                1, new BigDecimal("240.00"), BigDecimal.ZERO, new BigDecimal("240.00"), "CANCELADA", "WEB", "");

        PagoDTO pagoPeriodo = new PagoDTO(1, 1, "WYN-1", new BigDecimal("300.00"), "YAPE_PLIN", "YP-1",
                "V1.pdf", "VERIFICADO", 2, LocalDateTime.of(2026, 11, 2, 10, 0));

        when(tipoHabitacionDAO.findAll()).thenReturn(List.of(simple));
        when(habitacionDAO.findAll()).thenReturn(List.of(h101, h102));
        when(reservaDAO.findAll()).thenReturn(List.of(activa, cancelada));
        when(pagoDAO.findAll()).thenReturn(List.of(pagoPeriodo));

        ReporteIngresosResumenDTO rep = reporteService.generarReportePeriodo(ini, fin);

        assertEquals(2, rep.getTotalReservasPeriodo());
        assertEquals(new BigDecimal("600.00"), rep.getMontoTotalReservado());
        assertEquals(1, rep.getCantidadPagosVerificados());
        assertEquals(new BigDecimal("300.00"), rep.getMontoTotalCobrado());
        assertEquals(1, rep.getOcupacionPorTipo().size());
        assertEquals(20L, rep.getOcupacionPorTipo().get(0).getNochesDisponibles());
        assertEquals(5L, rep.getOcupacionPorTipo().get(0).getNochesOcupadas());
        assertEquals(new BigDecimal("25.00"), rep.getOcupacionPorTipo().get(0).getPorcentajeOcupacion());
    }

    @Test
    @DisplayName("Debe rechazar rango de fechas invalido donde fin es anterior a inicio")
    void shouldRejectInvalidPeriodRange() {
        assertThrows(IllegalArgumentException.class, () -> reporteService.generarReportePeriodo(
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 5)
        ));
    }
}
