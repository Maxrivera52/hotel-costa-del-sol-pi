package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import java.util.List;

/**
 * Contrato SOLID (Interface Segregation & Dependency Inversion) para la exportacion
 * de reportes gerenciales e inventarios en formato Microsoft Excel (.xlsx).
 */
public interface IReporteExportService {

    byte[] exportarInventarioHabitacionesExcel(List<HabitacionDTO> habitaciones);

    /** Listado de reservas tal como se recibe (por ejemplo, el filtrado en pantalla). */
    byte[] exportarReporteReservasExcel(List<ReservaDTO> reservas);

    /** Reservas de un reporte gerencial; la hoja indica el periodo, igual que Ocupacion e Ingresos/Pagos. */
    byte[] exportarReporteReservasPeriodoExcel(ReporteIngresosResumenDTO reporte);

    byte[] exportarReporteOcupacionExcel(ReporteIngresosResumenDTO reporte);

    byte[] exportarReporteIngresosPagosExcel(ReporteIngresosResumenDTO reporte);
}
