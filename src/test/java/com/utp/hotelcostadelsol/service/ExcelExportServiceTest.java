package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteOcupacionDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias TDD para ExcelExportService verificando la generacion de libros .xlsx con Apache POI.
 */
class ExcelExportServiceTest {

    private final IReporteExportService exportService = new ExcelExportService();

    @Test
    @DisplayName("Debe generar un libro Excel .xlsx valido para el inventario de habitaciones con Apache POI")
    void shouldGenerateRoomsInventoryExcelWorkbook() throws Exception {
        List<HabitacionDTO> habitaciones = List.of(
                new HabitacionDTO(1, 1, "101", 1, "Habitacion Simple Confort", "DISPONIBLE", new BigDecimal("120.00"), "Vista jardin"),
                new HabitacionDTO(2, 4, "401", 4, "Suite Junior Costa del Sol", "OCUPADA", new BigDecimal("320.00"), "Reserva VIP")
        );

        byte[] bytes = exportService.exportarInventarioHabitacionesExcel(habitaciones);

        assertNotNull(bytes);
        assertTrue(bytes.length > 0);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Inventario Habitaciones");
            assertNotNull(sheet);
            assertEquals("N° Habitación", sheet.getRow(0).getCell(1).getStringCellValue());
            assertEquals("101", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals(320.00, sheet.getRow(2).getCell(5).getNumericCellValue(), 0.01);
        }
    }

    @Test
    @DisplayName("Debe generar un libro Excel .xlsx valido para el reporte de reservas y totalizar ingresos")
    void shouldGenerateReservationsExcelWorkbook() throws Exception {
        List<ReservaDTO> reservas = List.of(
                new ReservaDTO(1, "WYN-2026-TEST01", 3, "Joel Cori", 2, "Matrimonial", 3, "201",
                        LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 22),
                        2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                        "CONFIRMADA", "WEB", "")
        );

        byte[] bytes = exportService.exportarReporteReservasExcel(reservas);

        assertNotNull(bytes);
        assertTrue(bytes.length > 0);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Reporte de Reservas");
            assertNotNull(sheet);
            assertEquals("WYN-2026-TEST01", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("20/10/2026", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("22/10/2026", sheet.getRow(1).getCell(5).getStringCellValue());
            assertEquals("TOTAL ACTIVO:", sheet.getRow(2).getCell(7).getStringCellValue());
            assertEquals(360.00, sheet.getRow(2).getCell(8).getNumericCellValue(), 0.01);
        }
    }

    @Test
    @DisplayName("Debe generar archivos .xlsx validos para Ocupacion e Ingresos/Pagos por periodo")
    void shouldGenerateOccupancyAndPaymentsExcelWorkbooks() throws Exception {
        ReporteIngresosResumenDTO resumen = resumenDeOctubre();

        byte[] ocBytes = exportService.exportarReporteOcupacionExcel(resumen);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(ocBytes))) {
            Sheet sheet = wb.getSheet("Ocupacion por Periodo");
            assertNotNull(sheet);
            assertEquals(PERIODO_OCTUBRE, sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Categoría", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("Simple", sheet.getRow(3).getCell(0).getStringCellValue());
        }

        byte[] pagBytes = exportService.exportarReporteIngresosPagosExcel(resumen);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(pagBytes))) {
            Sheet sheet = wb.getSheet("Ingresos y Pagos");
            assertNotNull(sheet);
            assertEquals(PERIODO_OCTUBRE, sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Fecha Pago", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("WYN-1", sheet.getRow(3).getCell(1).getStringCellValue());
            assertEquals("TOTAL COBRADO:", sheet.getRow(4).getCell(4).getStringCellValue());
            assertEquals(300.00, sheet.getRow(4).getCell(5).getNumericCellValue(), 0.01);
        }
    }

    @Test
    @DisplayName("El reporte de reservas por periodo indica el periodo en la primera fila de la hoja")
    void shouldStatePeriodInReservationsPeriodWorkbook() throws Exception {
        byte[] bytes = exportService.exportarReporteReservasPeriodoExcel(resumenDeOctubre());

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Reporte de Reservas");
            assertNotNull(sheet);
            assertEquals(PERIODO_OCTUBRE, sheet.getRow(0).getCell(0).getStringCellValue());
            assertNull(sheet.getRow(1), "Una fila en blanco separa el periodo de la tabla, para que Excel la filtre y ordene bien");
            assertEquals("Código Reserva", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("WYN-2026-OCT01", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("TOTAL ACTIVO:", sheet.getRow(4).getCell(7).getStringCellValue());
            assertEquals(360.00, sheet.getRow(4).getCell(8).getNumericCellValue(), 0.01);
        }
    }

    @Test
    @DisplayName("El texto del periodo no ensancha la primera columna: ocupa una celda combinada sobre la tabla")
    void shouldMergePeriodTitleAcrossTable() throws Exception {
        byte[] bytes = exportService.exportarReporteIngresosPagosExcel(resumenDeOctubre());

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Ingresos y Pagos");
            assertEquals(1, sheet.getNumMergedRegions());
            assertEquals("A1:F1", sheet.getMergedRegion(0).formatAsString());
        }
    }

    @Test
    @DisplayName("Un reporte por periodo sin fechas se rechaza: el archivo no puede salir sin indicar su periodo")
    void shouldRejectPeriodReportWithoutDates() {
        ReporteIngresosResumenDTO sinFechas = resumenDeOctubre();
        sinFechas.setFechaFin(null);

        assertThrows(IllegalArgumentException.class, () -> exportService.exportarReporteOcupacionExcel(sinFechas));
        assertThrows(IllegalArgumentException.class, () -> exportService.exportarReporteIngresosPagosExcel(sinFechas));
        assertThrows(IllegalArgumentException.class, () -> exportService.exportarReporteReservasPeriodoExcel(sinFechas));
    }

    private static final String PERIODO_OCTUBRE = "Período del 01/10/2026 al 31/10/2026";

    private static ReporteIngresosResumenDTO resumenDeOctubre() {
        ReporteIngresosResumenDTO resumen = new ReporteIngresosResumenDTO();
        resumen.setFechaInicio(LocalDate.of(2026, 10, 1));
        resumen.setFechaFin(LocalDate.of(2026, 10, 31));
        resumen.setOcupacionPorTipo(List.of(
                new ReporteOcupacionDTO(1, "Simple", 2, 20, 5, new BigDecimal("25.00"), 1)
        ));
        resumen.setPagos(List.of(
                new PagoDTO(1, 1, "WYN-1", new BigDecimal("300.00"), "YAPE_PLIN", "YP-1",
                        "V.pdf", "VERIFICADO", 2, LocalDateTime.of(2026, 10, 15, 10, 0))
        ));
        resumen.setReservas(List.of(
                new ReservaDTO(1, "WYN-2026-OCT01", 3, "Joel Cori", 2, "Matrimonial", 3, "201",
                        LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 22),
                        2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                        "CONFIRMADA", "WEB", "")
        ));
        return resumen;
    }
}
