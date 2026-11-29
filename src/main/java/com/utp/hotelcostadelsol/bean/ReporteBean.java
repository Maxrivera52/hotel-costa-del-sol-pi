package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.ReporteOcupacionDTO;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.ReporteService;
import com.utp.hotelcostadelsol.service.ValidadorCampos;
import jakarta.annotation.PostConstruct;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Collections;
import java.util.function.Function;

/**
 * Managed Bean (@ViewScoped) para reportes gerenciales por periodo (CU12 / RF11 / RN09).
 */
@Named("reporteBean")
@ViewScoped
public class ReporteBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private String fechaInicioStr;
    private String fechaFinStr;
    private ReporteIngresosResumenDTO resumen;
    private final Paginador<ReporteOcupacionDTO> paginadorOcupacion = new Paginador<>();
    private final Paginador<PagoDTO> paginadorPagos = new Paginador<>();

    private final ReporteService reporteService = new ReporteService();
    private final IReporteExportService exportService = new ExcelExportService();

    @PostConstruct
    public void init() {
        LocalDate hoy = LocalDate.now();
        this.fechaInicioStr = hoy.withDayOfMonth(1).toString();
        this.fechaFinStr = hoy.withDayOfMonth(hoy.lengthOfMonth()).toString();
        generar();
    }

    public void generar() {
        if (!tieneRolAdmin()) {
            // Los reportes gerenciales solo se generan para el Administrador
            this.resumen = null;
            this.paginadorOcupacion.reiniciar(Collections.emptyList());
            this.paginadorPagos.reiniciar(Collections.emptyList());
            return;
        }
        try {
            this.resumen = consultarPeriodo();
            this.paginadorOcupacion.reiniciar(this.resumen.getOcupacionPorTipo());
            this.paginadorPagos.reiniciar(this.resumen.getPagos());
        } catch (Exception e) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                ErrorSistema.notificar("Rango Inválido", e);
            }
        }
    }

    public void exportarReservasExcel() {
        exportar("Reporte_Reservas", exportService::exportarReporteReservasPeriodoExcel);
    }

    public void exportarOcupacionExcel() {
        exportar("Reporte_Ocupacion", exportService::exportarReporteOcupacionExcel);
    }

    public void exportarPagosExcel() {
        exportar("Reporte_Ingresos_Pagos", exportService::exportarReporteIngresosPagosExcel);
    }

    /** Consolidado del periodo escrito en el formulario; falla si las fechas no forman un rango valido. */
    private ReporteIngresosResumenDTO consultarPeriodo() {
        LocalDate ini = ValidadorCampos.parsearFechaIso(fechaInicioStr, "fecha de inicio");
        LocalDate fin = ValidadorCampos.parsearFechaIso(fechaFinStr, "fecha de fin");
        return reporteService.generarReportePeriodo(ini, fin);
    }

    /**
     * Exporta el periodo escrito en el formulario, no el ultimo reporte mostrado: si el usuario cambio
     * las fechas y no pulso "Generar Reporte", el archivo debe corresponder a las fechas que esta viendo.
     * El consolidado se consulta aparte y no reemplaza al de pantalla, porque una descarga no redibuja
     * la pagina y las tablas quedarian mostrando un periodo distinto al que pagina el servidor.
     */
    private void exportar(String nombreBase, Function<ReporteIngresosResumenDTO, byte[]> generador) {
        if (!tieneRolAdmin()) {
            return;
        }
        try {
            ReporteIngresosResumenDTO reporte = consultarPeriodo();
            String periodo = "_del_" + reporte.getFechaInicio() + "_al_" + reporte.getFechaFin();
            DescargaArchivo.excel(nombreBase + periodo, generador.apply(reporte));
        } catch (Exception e) {
            ErrorSistema.notificar("No se pudo exportar", e);
        }
    }

    private boolean tieneRolAdmin() {
        return SesionUsuario.esAdmin(SesionUsuario.actual());
    }

    public String getFechaInicioStr() { return fechaInicioStr; }
    public void setFechaInicioStr(String fechaInicioStr) { this.fechaInicioStr = fechaInicioStr; }
    public String getFechaFinStr() { return fechaFinStr; }
    public void setFechaFinStr(String fechaFinStr) { this.fechaFinStr = fechaFinStr; }
    public ReporteIngresosResumenDTO getResumen() { return resumen; }
    public Paginador<ReporteOcupacionDTO> getPaginadorOcupacion() { return paginadorOcupacion; }
    public Paginador<PagoDTO> getPaginadorPagos() { return paginadorPagos; }
}
