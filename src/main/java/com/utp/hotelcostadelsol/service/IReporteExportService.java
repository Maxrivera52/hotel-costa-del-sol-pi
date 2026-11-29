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

    byte[] exportarReporteReservasExcel(List<ReservaDTO> reservas);

    byte[] exportarReporteOcupacionExcel(ReporteIngresosResumenDTO reporte);

    byte[] exportarReporteIngresosPagosExcel(ReporteIngresosResumenDTO reporte);
}
