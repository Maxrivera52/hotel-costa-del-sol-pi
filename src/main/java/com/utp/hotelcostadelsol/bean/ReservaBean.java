package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.model.dto.CotizacionDTO;
import com.utp.hotelcostadelsol.model.dto.DisponibilidadDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.RecepcionService;
import com.utp.hotelcostadelsol.service.ReservaService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.OutputStream;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Managed Bean (@ViewScoped) para el modulo de Reservas, Buscador de Disponibilidad,
 * Cotizacion Dinamica y Exportacion de Reportes Excel con Apache POI.
 */
@Named("reservaBean")
@ViewScoped
public class ReservaBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = LoggerFactory.getLogger(ReservaBean.class);

    private List<ReservaDTO> listaReservas;
    private List<TipoHabitacionDTO> listaTipos;
    private List<HabitacionDTO> habitacionesDisponibles;

    // Buscador de disponibilidad (CU04 / RF05)
    private String busquedaCheckinStr;
    private String busquedaCheckoutStr;
    private Integer busquedaHuespedes = 1;
    private List<DisponibilidadDTO> resultadosDisponibilidad = new ArrayList<>();
    private boolean busquedaEjecutada = false;

    private String filtroEstado = "";
    private ReservaDTO nuevaReserva;
    private String fechaCheckinStr;
    private String fechaCheckoutStr;
    private CotizacionDTO cotizacionActual;

    private int totalReservas;
    private int pendientes;
    private int confirmadas;
    private int enCheckin;
    private BigDecimal ingresosTotales;

    private final ReservaService reservaService = new ReservaService();
    private final HabitacionService habitacionService = new HabitacionService();
    private final RecepcionService recepcionService = new RecepcionService();
    private final IReporteExportService exportService = new ExcelExportService();

    @PostConstruct
    public void init() {
        this.busquedaCheckinStr = LocalDate.now().plusDays(1).toString();
        this.busquedaCheckoutStr = LocalDate.now().plusDays(3).toString();
        this.busquedaHuespedes = 1;
        reiniciarFormulario();
        cargarDatos();
    }

    private void reiniciarFormulario() {
        this.nuevaReserva = new ReservaDTO();
        this.nuevaReserva.setClaveIdempotencia(UUID.randomUUID().toString());
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion != null && esRolCliente(sesion)) {
            this.nuevaReserva.setIdCliente(sesion.getIdUsuario());
            this.nuevaReserva.setNombreCliente(sesion.getNombreCompleto());
            this.nuevaReserva.setOrigen("WEB");
        } else {
            this.nuevaReserva.setIdCliente(3);
            this.nuevaReserva.setNombreCliente("Joel Cori Alarcón");
            this.nuevaReserva.setOrigen("RECEPCION");
        }
        this.nuevaReserva.setIdTipoHabitacion(2);
        this.nuevaReserva.setNumeroHuespedes(2);
        this.nuevaReserva.setPrecioServiciosExtra(BigDecimal.ZERO);
        this.nuevaReserva.setSolicitaFactura(Boolean.FALSE);
        this.fechaCheckinStr = LocalDate.now().plusDays(1).toString();
        this.fechaCheckoutStr = LocalDate.now().plusDays(3).toString();
        this.cotizacionActual = null;
    }

    public void cargarDatos() {
        List<ReservaDTO> base = reservaService.listarPorEstado(filtroEstado);
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion != null && esRolCliente(sesion)) {
            int idCliente = sesion.getIdUsuario();
            this.listaReservas = base.stream()
                    .filter(r -> r.getIdCliente() != null && r.getIdCliente() == idCliente)
                    .collect(Collectors.toList());
        } else {
            this.listaReservas = base;
        }

        for (ReservaDTO r : this.listaReservas) {
            if (r.getIdReserva() != null) {
                try {
                    r.setMontoPagado(recepcionService.obtenerTotalPagado(r.getIdReserva()));
                    r.setSaldoPendiente(recepcionService.calcularSaldoPendiente(r.getIdReserva()));
                } catch (Exception ex) {
                    LOGGER.debug("No se pudo calcular saldo para reserva {}: {}", r.getIdReserva(), ex.getMessage());
                }
            }
        }

        this.listaTipos = habitacionService.listarTipos();
        this.habitacionesDisponibles = habitacionService.listarDisponibles();

        Map<String, Integer> stats = reservaService.contarPorEstado();
        this.totalReservas = stats.getOrDefault("TOTAL", 0);
        this.pendientes = stats.getOrDefault("PENDIENTE", 0);
        this.confirmadas = stats.getOrDefault("CONFIRMADA", 0);
        this.enCheckin = stats.getOrDefault("CHECK_IN", 0);
        this.ingresosTotales = reservaService.obtenerTotalIngresosActivos();
    }

    public void buscarDisponibilidad() {
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(busquedaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(busquedaCheckoutStr));
            int huesp = busquedaHuespedes != null ? busquedaHuespedes : 1;
            this.resultadosDisponibilidad = reservaService.consultarDisponibilidad(ci, co, huesp);
            this.busquedaEjecutada = true;

            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        resultadosDisponibilidad.isEmpty() ? FacesMessage.SEVERITY_WARN : FacesMessage.SEVERITY_INFO,
                        "Consulta de Disponibilidad",
                        resultadosDisponibilidad.isEmpty()
                                ? "No se encontraron habitaciones disponibles para las fechas y huéspedes indicados."
                                : "Se encontraron " + resultadosDisponibilidad.size() + " opción(es) disponible(s)."
                ));
            }
        } catch (Exception e) {
            this.resultadosDisponibilidad = new ArrayList<>();
            this.busquedaEjecutada = true;
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Error en Búsqueda", e.getMessage()));
            }
        }
    }

    public void seleccionarDisponible(DisponibilidadDTO item) {
        if (item == null) {
            return;
        }
        this.fechaCheckinStr = this.busquedaCheckinStr;
        this.fechaCheckoutStr = this.busquedaCheckoutStr;
        this.nuevaReserva.setIdTipoHabitacion(item.getIdTipo());
        this.nuevaReserva.setNumeroHuespedes(this.busquedaHuespedes != null ? this.busquedaHuespedes : 1);
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion == null || !esRolCliente(sesion)) {
            this.nuevaReserva.setIdHabitacion(item.getIdHabitacion());
        }
        cotizar();
    }

    public void cotizar() {
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckoutStr));
            this.cotizacionActual = reservaService.calcularCotizacion(
                    nuevaReserva.getIdTipoHabitacion(), ci, co, nuevaReserva.getPrecioServiciosExtra()
            );
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_INFO,
                        "Cotización Calculada",
                        "Estancia de " + cotizacionActual.getNoches() + " noche(s) - Total estimado: S/ " + cotizacionActual.getMontoTotal()
                ));
            }
        } catch (Exception e) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Validación", e.getMessage()));
            }
        }
    }

    public void guardarReserva() {
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckoutStr));
            nuevaReserva.setFechaCheckin(ci);
            nuevaReserva.setFechaCheckout(co);

            UsuarioDTO sesion = obtenerUsuarioSesion();
            if (sesion != null && esRolCliente(sesion)) {
                nuevaReserva.setIdCliente(sesion.getIdUsuario());
                nuevaReserva.setNombreCliente(sesion.getNombreCompleto());
                nuevaReserva.setOrigen("WEB");
                nuevaReserva.setIdHabitacion(null);
            }

            ReservaDTO creada = reservaService.crearReserva(nuevaReserva);
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_INFO,
                        "Reserva Registrada",
                        "Código generado: " + creada.getCodigoReserva() + " por S/ " + creada.getMontoTotal()
                ));
            }

            reiniciarFormulario();
            cargarDatos();
        } catch (Exception e) {
            LOGGER.warn("Error de validacion al crear reserva: {}", e.getMessage());
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Error de Validación", e.getMessage()));
            }
        }
    }

    public void cancelar(ReservaDTO reserva) {
        UsuarioDTO sesion = obtenerUsuarioSesion();
        int idActor = sesion != null ? sesion.getIdUsuario() : 1;
        if (sesion != null && esRolCliente(sesion) && (reserva.getIdCliente() == null || reserva.getIdCliente() != sesion.getIdUsuario())) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_ERROR,
                        "Acceso Denegado (RBAC)",
                        "Solo puede cancelar sus propias reservas."
                ));
            }
            return;
        }
        boolean ok = reservaService.cancelarReserva(reserva.getIdReserva(), idActor);
        if (ok) {
            cargarDatos();
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_WARN,
                        "Reserva Cancelada",
                        "La reserva " + reserva.getCodigoReserva() + " cambió a estado CANCELADA."
                ));
            }
        }
    }

    public void filtrar() {
        cargarDatos();
    }

    public void limpiarFiltros() {
        this.filtroEstado = "";
        cargarDatos();
    }

    public void exportarExcel() {
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion != null && esRolCliente(sesion)) {
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_ERROR,
                        "Acceso Denegado (RBAC)",
                        "La exportación ejecutiva de reservas está reservada para Administración y Recepción."
                ));
            }
            return;
        }
        try {
            byte[] excelBytes = exportService.exportarReporteReservasExcel(listaReservas);
            FacesContext fc = FacesContext.getCurrentInstance();
            ExternalContext ec = fc.getExternalContext();
            ec.responseReset();
            ec.setResponseContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            ec.setResponseContentLength(excelBytes.length);
            ec.setResponseHeader("Content-Disposition", "attachment; filename=\"Reporte_Reservas_CostaDelSol.xlsx\"");

            try (OutputStream out = ec.getResponseOutputStream()) {
                out.write(excelBytes);
                out.flush();
            }
            fc.responseComplete();
        } catch (Exception e) {
            LOGGER.error("Error al exportar Excel de reservas: {}", e.getMessage());
            FacesContext fc = FacesContext.getCurrentInstance();
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_ERROR,
                        "Error Apache POI",
                        "No se pudo exportar el reporte Excel."
                ));
            }
        }
    }

    private UsuarioDTO obtenerUsuarioSesion() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return null;
        }
        Object user = fc.getExternalContext().getSessionMap().get(LoginBean.SESSION_USER_KEY);
        return (user instanceof UsuarioDTO u) ? u : null;
    }

    private boolean esRolCliente(UsuarioDTO u) {
        if (u == null) {
            return false;
        }
        return Rol.ROLE_CLIENTE == Rol.fromCodigo(u.getRolCodigo())
                || u.getIdRol() == Rol.ROLE_CLIENTE.getIdRol();
    }

    public List<ReservaDTO> getListaReservas() { return listaReservas; }
    public List<TipoHabitacionDTO> getListaTipos() { return listaTipos; }
    public List<HabitacionDTO> getHabitacionesDisponibles() { return habitacionesDisponibles; }
    public String getBusquedaCheckinStr() { return busquedaCheckinStr; }
    public void setBusquedaCheckinStr(String busquedaCheckinStr) { this.busquedaCheckinStr = busquedaCheckinStr; }
    public String getBusquedaCheckoutStr() { return busquedaCheckoutStr; }
    public void setBusquedaCheckoutStr(String busquedaCheckoutStr) { this.busquedaCheckoutStr = busquedaCheckoutStr; }
    public Integer getBusquedaHuespedes() { return busquedaHuespedes; }
    public void setBusquedaHuespedes(Integer busquedaHuespedes) { this.busquedaHuespedes = busquedaHuespedes; }
    public List<DisponibilidadDTO> getResultadosDisponibilidad() { return resultadosDisponibilidad; }
    public boolean isBusquedaEjecutada() { return busquedaEjecutada; }
    public String getFiltroEstado() { return filtroEstado; }
    public void setFiltroEstado(String filtroEstado) { this.filtroEstado = filtroEstado; }
    public ReservaDTO getNuevaReserva() { return nuevaReserva; }
    public void setNuevaReserva(ReservaDTO nuevaReserva) { this.nuevaReserva = nuevaReserva; }
    public String getFechaCheckinStr() { return fechaCheckinStr; }
    public void setFechaCheckinStr(String fechaCheckinStr) { this.fechaCheckinStr = fechaCheckinStr; }
    public String getFechaCheckoutStr() { return fechaCheckoutStr; }
    public void setFechaCheckoutStr(String fechaCheckoutStr) { this.fechaCheckoutStr = fechaCheckoutStr; }
    public CotizacionDTO getCotizacionActual() { return cotizacionActual; }
    public int getTotalReservas() { return totalReservas; }
    public int getPendientes() { return pendientes; }
    public int getConfirmadas() { return confirmadas; }
    public int getEnCheckin() { return enCheckin; }
    public BigDecimal getIngresosTotales() { return ingresosTotales; }
}
