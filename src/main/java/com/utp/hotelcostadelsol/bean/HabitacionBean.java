package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.config.PaginacionConfig;
import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.ValidadorCampos;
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

/**
 * Managed Bean (@ViewScoped) para la gestion integral del inventario de habitaciones,
 * categorias/tarifas, bloqueos por fechas y exportacion Excel con Apache POI.
 */
@Named("habitacionBean")
@ViewScoped
public class HabitacionBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = LoggerFactory.getLogger(HabitacionBean.class);

    private List<HabitacionDTO> listaHabitaciones = new ArrayList<>();
    private List<TipoHabitacionDTO> listaTipos = new ArrayList<>();
    private List<TipoHabitacionDTO> todosTipos = new ArrayList<>();
    private List<BloqueoHabitacionDTO> bloqueosActivos = new ArrayList<>();

    private final Paginador<HabitacionDTO> paginadorHabitaciones = new Paginador<>();
    private final Paginador<TipoHabitacionDTO> paginadorTipos = new Paginador<>(PaginacionConfig.getCompactPageSize());
    private final Paginador<BloqueoHabitacionDTO> paginadorBloqueos = new Paginador<>(PaginacionConfig.getCompactPageSize());

    private String filtroEstado = "";
    private Integer filtroTipo = 0;

    private HabitacionDTO nuevaHabitacion;
    private HabitacionDTO habitacionEnEdicion;
    private TipoHabitacionDTO tipoEnEdicion;

    // Bloqueos por rango de fechas
    private Integer idHabitacionBloqueo;
    private String bloqueoInicioStr;
    private String bloqueoFinStr;
    private String bloqueoMotivo;

    private int totalHabitaciones;
    private int disponibles;
    private int ocupadas;
    private int mantenimiento;

    private final HabitacionService habitacionService = new HabitacionService();
    private final IReporteExportService exportService = new ExcelExportService();

    @PostConstruct
    public void init() {
        reiniciarNuevaHabitacion();
        reiniciarTipoEnEdicion();
        this.bloqueoInicioStr = LocalDate.now().plusDays(1).toString();
        this.bloqueoFinStr = LocalDate.now().plusDays(3).toString();
        ErrorSistema.cargar(this::cargarDatos);
    }

    private void reiniciarNuevaHabitacion() {
        this.nuevaHabitacion = new HabitacionDTO();
        this.nuevaHabitacion.setPrecioPorNoche(new BigDecimal("150.00"));
        this.nuevaHabitacion.setPiso(1);
        this.nuevaHabitacion.setIdTipo(1);
    }

    private void reiniciarTipoEnEdicion() {
        this.tipoEnEdicion = new TipoHabitacionDTO();
        this.tipoEnEdicion.setCapacidadMaxima(2);
        this.tipoEnEdicion.setPrecioBaseNoche(new BigDecimal("200.00"));
        this.tipoEnEdicion.setActivo(true);
    }

    public void cargarDatos() {
        this.listaHabitaciones = habitacionService.listarPorFiltro(filtroEstado, filtroTipo);
        this.listaTipos = habitacionService.listarTipos();
        this.todosTipos = habitacionService.listarTodosTipos();
        this.bloqueosActivos = habitacionService.listarBloqueosActivos();
        this.paginadorHabitaciones.actualizar(this.listaHabitaciones);
        this.paginadorTipos.actualizar(this.todosTipos);
        this.paginadorBloqueos.actualizar(this.bloqueosActivos);

        Map<String, Integer> stats = habitacionService.obtenerResumenEstados();
        this.totalHabitaciones = stats.getOrDefault("TOTAL", 0);
        this.disponibles = stats.getOrDefault("DISPONIBLE", 0);
        this.ocupadas = stats.getOrDefault("OCUPADA", 0);
        this.mantenimiento = stats.getOrDefault("MANTENIMIENTO", 0);
    }

    public void filtrar() {
        this.listaHabitaciones = habitacionService.listarPorFiltro(filtroEstado, filtroTipo);
        this.paginadorHabitaciones.reiniciar(this.listaHabitaciones);
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_INFO,
                    "Filtro aplicado",
                    "Se encontraron " + listaHabitaciones.size() + " habitaciones."
            ));
        }
    }

    public void limpiarFiltros() {
        this.filtroEstado = "";
        this.filtroTipo = 0;
        cargarDatos();
        this.paginadorHabitaciones.reiniciar(this.listaHabitaciones);
    }

    public void guardarHabitacion() {
        if (!tieneRolAdmin()) {
            agregarMensajeError("Acceso Denegado (RBAC)", "Solo el rol Administrador puede registrar nuevas habitaciones.");
            return;
        }
        if (StringUtils.isBlank(nuevaHabitacion.getNumero())) {
            agregarMensajeError("Validación", "El número de habitación es obligatorio.");
            return;
        }

        asignarNombreTipo(nuevaHabitacion);

        try {
            boolean exito = habitacionService.registrarHabitacion(nuevaHabitacion, obtenerIdActor());
            if (exito) {
                agregarMensajeInfo("Registro Exitoso", "Habitación " + nuevaHabitacion.getNumero() + " guardada en base de datos.");
                reiniciarNuevaHabitacion();
                cargarDatos();
            } else {
                agregarMensajeError("Error", "No se pudo registrar la habitación.");
            }
        } catch (Exception e) {
            ErrorSistema.notificar("Validación", e);
        }
    }

    public void seleccionarParaEditar(HabitacionDTO hab) {
        if (!tieneRolAdmin() || hab == null) {
            return;
        }
        HabitacionDTO copia = new HabitacionDTO(
                hab.getIdHabitacion(), hab.getIdTipo(), hab.getNumero(), hab.getPiso(),
                hab.getTipoNombre(), hab.getEstado(), hab.getPrecioPorNoche(), hab.getObservaciones()
        );
        copia.setActivo(hab.isActivo());
        this.habitacionEnEdicion = copia;
    }

    public void actualizarHabitacion() {
        if (!tieneRolAdmin() || habitacionEnEdicion == null) {
            return;
        }
        asignarNombreTipo(habitacionEnEdicion);
        try {
            boolean ok = habitacionService.actualizarHabitacion(habitacionEnEdicion, obtenerIdActor());
            if (ok) {
                agregarMensajeInfo("Habitación Actualizada",
                        "Habitación " + habitacionEnEdicion.getNumero() + " actualizada correctamente.");
                this.habitacionEnEdicion = null;
                cargarDatos();
            }
        } catch (Exception e) {
            ErrorSistema.notificar("Error de Validación", e);
        }
    }

    public void cancelarEdicion() {
        this.habitacionEnEdicion = null;
    }

    public void cambiarActivo(HabitacionDTO hab) {
        if (!tieneRolAdmin() || hab == null) {
            return;
        }
        try {
            boolean destino = !hab.isActivo();
            boolean ok = habitacionService.cambiarActivoHabitacion(hab.getIdHabitacion(), destino, obtenerIdActor());
            if (ok) {
                agregarMensajeInfo("Catálogo Actualizado",
                        "Habitación " + hab.getNumero() + (destino ? " activada." : " desactivada (historial conservado)."));
                cargarDatos();
            }
        } catch (Exception e) {
            ErrorSistema.notificar("Operación Rechazada", e);
        }
    }

    public void cambiarEstado(HabitacionDTO hab, String nuevoEstado) {
        if (!tieneRolPersonalOperativo()) {
            agregarMensajeError("Acceso Denegado (RBAC)", "No cuenta con permisos para modificar el estado de las habitaciones.");
            return;
        }
        try {
            boolean ok = habitacionService.actualizarEstado(hab.getIdHabitacion(), nuevoEstado, obtenerIdActor());
            if (ok) {
                hab.setEstado(nuevoEstado);
                cargarDatos();
                agregarMensajeInfo("Estado Actualizado", "Habitación " + hab.getNumero() + " cambió a estado " + nuevoEstado);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            ErrorSistema.notificar("Operación Rechazada", e);
        }
    }

    public void seleccionarTipoParaEditar(TipoHabitacionDTO tipo) {
        if (!tieneRolAdmin() || tipo == null) {
            return;
        }
        TipoHabitacionDTO copia = new TipoHabitacionDTO(
                tipo.getIdTipo(), tipo.getCodigo(), tipo.getNombre(),
                tipo.getDescripcion(), tipo.getPrecioBaseNoche(), tipo.getCapacidadMaxima()
        );
        copia.setImagenUrl(tipo.getImagenUrl());
        copia.setActivo(tipo.isActivo());
        this.tipoEnEdicion = copia;
    }

    public void limpiarTipoEnEdicion() {
        reiniciarTipoEnEdicion();
    }

    public void guardarTipo() {
        if (!tieneRolAdmin()) {
            agregarMensajeError("Acceso Denegado", "Solo el Administrador puede gestionar categorías.");
            return;
        }
        try {
            TipoHabitacionDTO guardado = habitacionService.guardarTipoHabitacion(tipoEnEdicion, obtenerIdActor());
            agregarMensajeInfo("Categoría Guardada", "Tipo '" + guardado.getNombre() + "' actualizado y caché refrescada.");
            reiniciarTipoEnEdicion();
            cargarDatos();
        } catch (Exception e) {
            ErrorSistema.notificar("Error en Categoría", e);
        }
    }

    public void programarBloqueo() {
        if (!tieneRolAdmin()) {
            agregarMensajeError("Acceso Denegado", "Solo el Administrador puede programar bloqueos.");
            return;
        }
        try {
            if (idHabitacionBloqueo == null) {
                throw new IllegalArgumentException("Debe seleccionar una habitación.");
            }
            LocalDate ini = ValidadorCampos.parsearFechaIso(bloqueoInicioStr, "fecha de inicio");
            LocalDate fin = ValidadorCampos.parsearFechaIso(bloqueoFinStr, "fecha de fin");
            BloqueoHabitacionDTO b = habitacionService.programarBloqueo(idHabitacionBloqueo, ini, fin, bloqueoMotivo, obtenerIdActor());
            agregarMensajeInfo("Bloqueo Programado",
                    "Habitación " + b.getNumeroHabitacion() + " bloqueada del " + b.getFechaInicio() + " al " + b.getFechaFin() + ".");
            this.bloqueoMotivo = null;
            cargarDatos();
        } catch (Exception e) {
            ErrorSistema.notificar("No se pudo programar bloqueo", e);
        }
    }

    public void levantarBloqueo(BloqueoHabitacionDTO b) {
        if (!tieneRolAdmin() || b == null || b.getIdBloqueo() == null) {
            return;
        }
        if (habitacionService.desactivarBloqueo(b.getIdBloqueo(), obtenerIdActor())) {
            agregarMensajeInfo("Bloqueo Levantado", "El bloqueo de la habitación " + b.getNumeroHabitacion() + " fue desactivado.");
            cargarDatos();
        }
    }

    public void exportarExcel() {
        if (!tieneRolPersonalOperativo()) {
            agregarMensajeError("Acceso Denegado (RBAC)", "Solo el personal autorizado puede exportar el inventario Excel.");
            return;
        }
        try {
            byte[] excelBytes = exportService.exportarInventarioHabitacionesExcel(listaHabitaciones);
            FacesContext fc = FacesContext.getCurrentInstance();
            ExternalContext ec = fc.getExternalContext();
            ec.responseReset();
            ec.setResponseContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            ec.setResponseContentLength(excelBytes.length);
            ec.setResponseHeader("Content-Disposition", "attachment; filename=\"Inventario_Habitaciones_CostaDelSol.xlsx\"");

            try (OutputStream out = ec.getResponseOutputStream()) {
                out.write(excelBytes);
                out.flush();
            }
            fc.responseComplete();
        } catch (Exception e) {
            LOGGER.error("Error al exportar Excel de habitaciones: {}", e.getMessage());
            agregarMensajeError("Error Apache POI", "No se pudo generar el archivo Excel.");
        }
    }

    private void asignarNombreTipo(HabitacionDTO hab) {
        if (todosTipos == null) {
            return;
        }
        for (TipoHabitacionDTO t : todosTipos) {
            if (t.getIdTipo() == hab.getIdTipo()) {
                hab.setTipoNombre(t.getNombre());
                break;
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

    private int obtenerIdActor() {
        UsuarioDTO u = obtenerUsuarioSesion();
        return u != null && u.getIdUsuario() > 0 ? u.getIdUsuario() : 1;
    }

    private boolean tieneRolAdmin() {
        UsuarioDTO u = obtenerUsuarioSesion();
        if (u == null) {
            return false;
        }
        return Rol.ROLE_ADMIN == Rol.fromCodigo(u.getRolCodigo()) || u.getIdRol() == Rol.ROLE_ADMIN.getIdRol();
    }

    private boolean tieneRolPersonalOperativo() {
        UsuarioDTO u = obtenerUsuarioSesion();
        if (u == null) {
            return false;
        }
        Rol r = Rol.fromCodigo(u.getRolCodigo());
        return r == Rol.ROLE_ADMIN || r == Rol.ROLE_RECEPCION
                || u.getIdRol() == Rol.ROLE_ADMIN.getIdRol()
                || u.getIdRol() == Rol.ROLE_RECEPCION.getIdRol();
    }

    private void agregarMensajeError(String resumen, String detalle) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, resumen, detalle));
        }
    }

    private void agregarMensajeInfo(String resumen, String detalle) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, resumen, detalle));
        }
    }

    public List<HabitacionDTO> getListaHabitaciones() { return listaHabitaciones; }
    public Paginador<HabitacionDTO> getPaginadorHabitaciones() { return paginadorHabitaciones; }
    public Paginador<TipoHabitacionDTO> getPaginadorTipos() { return paginadorTipos; }
    public Paginador<BloqueoHabitacionDTO> getPaginadorBloqueos() { return paginadorBloqueos; }
    public List<TipoHabitacionDTO> getListaTipos() { return listaTipos; }
    public List<TipoHabitacionDTO> getTodosTipos() { return todosTipos; }
    public List<BloqueoHabitacionDTO> getBloqueosActivos() { return bloqueosActivos; }
    public String getFiltroEstado() { return filtroEstado; }
    public void setFiltroEstado(String filtroEstado) { this.filtroEstado = filtroEstado; }
    public Integer getFiltroTipo() { return filtroTipo; }
    public void setFiltroTipo(Integer filtroTipo) { this.filtroTipo = filtroTipo; }
    public HabitacionDTO getNuevaHabitacion() { return nuevaHabitacion; }
    public void setNuevaHabitacion(HabitacionDTO nuevaHabitacion) { this.nuevaHabitacion = nuevaHabitacion; }
    public HabitacionDTO getHabitacionEnEdicion() { return habitacionEnEdicion; }
    public TipoHabitacionDTO getTipoEnEdicion() { return tipoEnEdicion; }
    public Integer getIdHabitacionBloqueo() { return idHabitacionBloqueo; }
    public void setIdHabitacionBloqueo(Integer idHabitacionBloqueo) { this.idHabitacionBloqueo = idHabitacionBloqueo; }
    public String getBloqueoInicioStr() { return bloqueoInicioStr; }
    public void setBloqueoInicioStr(String bloqueoInicioStr) { this.bloqueoInicioStr = bloqueoInicioStr; }
    public String getBloqueoFinStr() { return bloqueoFinStr; }
    public void setBloqueoFinStr(String bloqueoFinStr) { this.bloqueoFinStr = bloqueoFinStr; }
    public String getBloqueoMotivo() { return bloqueoMotivo; }
    public void setBloqueoMotivo(String bloqueoMotivo) { this.bloqueoMotivo = bloqueoMotivo; }
    public int getTotalHabitaciones() { return totalHabitaciones; }
    public int getDisponibles() { return disponibles; }
    public int getOcupadas() { return ocupadas; }
    public int getMantenimiento() { return mantenimiento; }
}
