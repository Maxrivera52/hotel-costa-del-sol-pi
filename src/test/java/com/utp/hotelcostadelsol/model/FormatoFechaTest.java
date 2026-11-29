package com.utp.hotelcostadelsol.model;

import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pruebas del formato de fecha que ve el usuario: dia/mes/año en pantallas, Excel, PDF y mensajes.
 */
class FormatoFechaTest {

    @Test
    @DisplayName("Una fecha se muestra como dia/mes/año con ceros a la izquierda")
    void shouldFormatDateAsDayMonthYear() {
        assertEquals("03/12/2026", FormatoFecha.corta(LocalDate.of(2026, 12, 3)));
        assertEquals("29/11/2026", FormatoFecha.corta(LocalDate.of(2026, 11, 29)));
    }

    @Test
    @DisplayName("La ausencia de fecha se muestra como un guion, no como la palabra null")
    void shouldShowDashWhenThereIsNoDate() {
        assertEquals("-", FormatoFecha.corta(null));
        assertEquals("03/12/2026 al -", FormatoFecha.rango(LocalDate.of(2026, 12, 3), null));
    }

    @Test
    @DisplayName("Un rango une las dos fechas con 'al'")
    void shouldFormatRange() {
        assertEquals("03/12/2026 al 05/12/2026",
                FormatoFecha.rango(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5)));
    }

    @Test
    @DisplayName("La reserva y el bloqueo exponen sus fechas ya formateadas para las vistas")
    void shouldExposeFormattedDatesOnDtos() {
        ReservaDTO reserva = new ReservaDTO();
        reserva.setFechaCheckin(LocalDate.of(2026, 12, 3));
        reserva.setFechaCheckout(LocalDate.of(2026, 12, 5));
        assertEquals("03/12/2026", reserva.getFechaCheckinFormateada());
        assertEquals("05/12/2026", reserva.getFechaCheckoutFormateada());

        BloqueoHabitacionDTO bloqueo = new BloqueoHabitacionDTO();
        bloqueo.setFechaInicio(LocalDate.of(2026, 1, 9));
        bloqueo.setFechaFin(LocalDate.of(2026, 1, 12));
        assertEquals("09/01/2026", bloqueo.getFechaInicioFormateada());
        assertEquals("12/01/2026", bloqueo.getFechaFinFormateada());

        assertEquals("-", new ReservaDTO().getFechaCheckinFormateada());
    }
}
