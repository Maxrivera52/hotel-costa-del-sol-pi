package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.model.dto.ReporteIngresosResumenDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.ReporteService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.OutputStream;
import java.io.Serializable;
import java.time.LocalDate;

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
        try {
            LocalDate ini = LocalDate.parse(StringUtils.trimToEmpty(fechaInicioStr));
            LocalDate fin = LocalDate.parse(StringUtils.trimToEmpty(fechaFinStr));
            this.resumen = reporteService.generarReportePeriodo(ini, fin);
        } catch (Exception e) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Rango Inválido", e.getMessage()));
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
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Error Apache POI", e.getMessage()));
            }
        }
    }

    private boolean tieneRolAdmin() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return false;
        }
        Object attr = fc.getExternalContext().getSessionMap().get(LoginBean.SESSION_USER_KEY);
        if (attr instanceof UsuarioDTO u) {
            return Rol.ROLE_ADMIN == Rol.fromCodigo(u.getRolCodigo()) || u.getIdRol() == Rol.ROLE_ADMIN.getIdRol();
        }
        return false;
    }

    public String getFechaInicioStr() { return fechaInicioStr; }
    public void setFechaInicioStr(String fechaInicioStr) { this.fechaInicioStr = fechaInicioStr; }
    public String getFechaFinStr() { return fechaFinStr; }
    public void setFechaFinStr(String fechaFinStr) { this.fechaFinStr = fechaFinStr; }
    public ReporteIngresosResumenDTO getResumen() { return resumen; }
}
