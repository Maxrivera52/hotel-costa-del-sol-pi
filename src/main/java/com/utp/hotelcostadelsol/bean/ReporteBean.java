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
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.OutputStream;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Collections;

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
            LocalDate ini = ValidadorCampos.parsearFechaIso(fechaInicioStr, "fecha de inicio");
            LocalDate fin = ValidadorCampos.parsearFechaIso(fechaFinStr, "fecha de fin");
            this.resumen = reporteService.generarReportePeriodo(ini, fin);
            if (this.resumen != null) {
                this.paginadorOcupacion.reiniciar(this.resumen.getOcupacionPorTipo());
                this.paginadorPagos.reiniciar(this.resumen.getPagos());
            } else {
                this.paginadorOcupacion.reiniciar(Collections.emptyList());
                this.paginadorPagos.reiniciar(Collections.emptyList());
            }
        } catch (Exception e) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                ErrorSistema.notificar("Rango Inválido", e);
            }
        }
    }

    public void exportarReservasExcel() {
        if (!tieneRolAdmin() || resumen == null) {
            return;
        }
        enviarExcel(exportService.exportarReporteReservasExcel(resumen.getReservas()), "Reporte_Reservas_Periodo.xlsx");
    }

    public void exportarOcupacionExcel() {
        if (!tieneRolAdmin() || resumen == null) {
            return;
        }
        enviarExcel(exportService.exportarReporteOcupacionExcel(resumen), "Reporte_Ocupacion_Periodo.xlsx");
    }

    public void exportarPagosExcel() {
        if (!tieneRolAdmin() || resumen == null) {
            return;
        }
        enviarExcel(exportService.exportarReporteIngresosPagosExcel(resumen), "Reporte_Ingresos_Pagos_Periodo.xlsx");
    }

    private void enviarExcel(byte[] bytes, String filename) {
        try {
            FacesContext fc = FacesContext.getCurrentInstance();
            ExternalContext ec = fc.getExternalContext();
            ec.responseReset();
            ec.setResponseContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            ec.setResponseContentLength(bytes.length);
            ec.setResponseHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
            try (OutputStream out = ec.getResponseOutputStream()) {
                out.write(bytes);
                out.flush();
            }
            fc.responseComplete();
        } catch (Exception e) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                ErrorSistema.notificar("Error Apache POI", e);
            }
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
