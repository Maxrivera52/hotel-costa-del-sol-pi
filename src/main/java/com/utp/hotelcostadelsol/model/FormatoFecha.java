package com.utp.hotelcostadelsol.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Formato unico con el que el aplicativo muestra una fecha sin hora (pantallas, Excel, PDF y mensajes):
 * dia/mes/año, el mismo que ya usan las fechas con hora (pagos, estancias, comprobantes).
 * <p>
 * Solo es para mostrar. Los campos de fecha de los formularios y los nombres de archivo siguen usando
 * el formato ISO AAAA-MM-DD ({@link LocalDate#toString()}).
 */
public final class FormatoFecha {

    private static final DateTimeFormatter CORTA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String SIN_FECHA = "-";

    private FormatoFecha() {
        // Clase utilitaria no instanciable
    }

    /** Fecha como {@code 03/12/2026}; un guion si no hay fecha. */
    public static String corta(LocalDate fecha) {
        return fecha != null ? fecha.format(CORTA) : SIN_FECHA;
    }

    /** Rango como {@code 03/12/2026 al 05/12/2026}. */
    public static String rango(LocalDate inicio, LocalDate fin) {
        return corta(inicio) + " al " + corta(fin);
    }
}
