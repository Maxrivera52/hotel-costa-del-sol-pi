package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.CotizacionDTO;
import com.utp.hotelcostadelsol.model.dto.DisponibilidadDTO;
import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaServicioDetalleDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import com.utp.hotelcostadelsol.service.CatalogoComercialService;
import com.utp.hotelcostadelsol.service.ComprobantePdfService;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.IComprobantePdfService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.RecepcionService;
import com.utp.hotelcostadelsol.service.ReservaService;
import com.utp.hotelcostadelsol.service.UsuarioService;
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

/**
 * Managed Bean (@ViewScoped) para Reservas, Buscador de Disponibilidad,
 * Edicion, Detalle con Pagos/Huespedes, Exportacion Excel y Descarga PDF.
 */
@Named("reservaBean")
@ViewScoped
public class ReservaBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = LoggerFactory.getLogger(ReservaBean.class);

    private List<ReservaDTO> listaReservas;
    private List<TipoHabitacionDTO> listaTipos;
    private List<HabitacionDTO> habitacionesDisponibles;
    private List<PaqueteDTO> listaPaquetes;
    private List<ServicioAdicionalDTO> listaServiciosAdicionales;
    private List<String> serviciosSeleccionadosIds = new ArrayList<>();
    /** Clientes activos entre los que el personal operativo elige al titular de la reserva. */
    private List<UsuarioDTO> listaClientes = new ArrayList<>();

    // Buscador de disponibilidad (CU04)
    private String busquedaCheckinStr;
    private String busquedaCheckoutStr;
    private Integer busquedaHuespedes = 1;
    private List<DisponibilidadDTO> resultadosDisponibilidad = new ArrayList<>();
    private boolean busquedaEjecutada = false;

    // Filtros avanzados (CU06)
    private String filtroEstado = "";
    private String filtroFechaDesdeStr;
    private String filtroFechaHastaStr;
    private String filtroTexto;

    // Nueva reserva
    private ReservaDTO nuevaReserva;
    private String fechaCheckinStr;
    private String fechaCheckoutStr;
    private CotizacionDTO cotizacionActual;

    // Edicion de reserva existente
    private ReservaDTO reservaEnEdicion;
    private String editCheckinStr;
    private String editCheckoutStr;

    // Detalle de reserva (CU06)
    private ReservaDTO reservaDetalle;
    private List<PagoDTO> pagosDetalle = new ArrayList<>();
    private List<HuespedEstanciaDTO> huespedesDetalle = new ArrayList<>();
    private List<ReservaServicioDetalleDTO> serviciosDetalle = new ArrayList<>();

    private int totalReservas;
    private int pendientes;
    private int confirmadas;
    private int enCheckin;
    private BigDecimal ingresosTotales;

    private final ReservaService reservaService = new ReservaService();
    private final HabitacionService habitacionService = new HabitacionService();
    private final RecepcionService recepcionService = new RecepcionService();
    private final CatalogoComercialService catalogoService = new CatalogoComercialService();
    private final IReporteExportService exportService = new ExcelExportService();
    private final IComprobantePdfService pdfService = new ComprobantePdfService();
    private final IUsuarioDAO usuarioDAO = new UsuarioDAO();
    private final UsuarioService usuarioService = new UsuarioService();

    @PostConstruct
    public void init() {
        this.busquedaCheckinStr = LocalDate.now().plusDays(1).toString();
        this.busquedaCheckoutStr = LocalDate.now().plusDays(3).toString();
        this.busquedaHuespedes = 1;
        reiniciarFormulario();
        preseleccionarPaqueteDesdeUrl();
        cargarDatos();
    }

    private void preseleccionarPaqueteDesdeUrl() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return;
        }
        String raw = fc.getExternalContext().getRequestParameterMap().get("paquete");
        if (StringUtils.isNotBlank(raw)) {
            try {
                int idPaq = Integer.parseInt(raw.trim());
                if (idPaq > 0) {
                    this.nuevaReserva.setIdPaquete(idPaq);
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private void reiniciarFormulario() {
        this.nuevaReserva = new ReservaDTO();
        this.nuevaReserva.setClaveIdempotencia(UUID.randomUUID().toString());
        this.serviciosSeleccionadosIds = new ArrayList<>();
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion != null && esRolCliente(sesion)) {
            this.nuevaReserva.setIdCliente(sesion.getIdUsuario());
            this.nuevaReserva.setNombreCliente(sesion.getNombreCompleto());
            this.nuevaReserva.setOrigen("WEB");
        } else {
            // El personal operativo debe elegir expresamente al cliente titular
            this.nuevaReserva.setIdCliente(null);
            this.nuevaReserva.setNombreCliente(null);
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
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion == null) {
            // Sin sesion no se expone ninguna reserva (defensa adicional al filtro de seguridad)
            this.listaReservas = new ArrayList<>();
            this.listaTipos = new ArrayList<>();
            this.habitacionesDisponibles = new ArrayList<>();
            this.listaPaquetes = new ArrayList<>();
            this.listaServiciosAdicionales = new ArrayList<>();
            this.listaClientes = new ArrayList<>();
            this.totalReservas = 0;
            this.pendientes = 0;
            this.confirmadas = 0;
            this.enCheckin = 0;
            this.ingresosTotales = BigDecimal.ZERO;
            return;
        }
        boolean esStaff = SesionUsuario.esPersonalOperativo(sesion);
        Integer idClienteFiltro = esStaff ? null : sesion.getIdUsuario();
        this.listaClientes = esStaff
                ? usuarioService.listarUsuarios("", Rol.ROLE_CLIENTE.getIdRol(), "ACTIVO")
                : new ArrayList<>();

        LocalDate desde = parseOptionalDate(filtroFechaDesdeStr);
        LocalDate hasta = parseOptionalDate(filtroFechaHastaStr);

        this.listaReservas = reservaService.buscarPorFiltros(
                filtroEstado, desde, hasta,
                (idClienteFiltro == null ? filtroTexto : null),
                idClienteFiltro
        );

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
        this.listaPaquetes = catalogoService.listarPaquetes();
        this.listaServiciosAdicionales = catalogoService.listarServiciosAdicionales();

        Map<String, Integer> stats = reservaService.contarPorEstado();
        this.totalReservas = stats.getOrDefault("TOTAL", 0);
        this.pendientes = stats.getOrDefault("PENDIENTE", 0);
        this.confirmadas = stats.getOrDefault("CONFIRMADA", 0);
        this.enCheckin = stats.getOrDefault("CHECK_IN", 0);
        this.ingresosTotales = reservaService.obtenerTotalIngresosActivos();
    }

    public void buscarDisponibilidad() {
        if (denegarSinSesion()) {
            return;
        }
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(busquedaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(busquedaCheckoutStr));
            int huesp = busquedaHuespedes != null ? busquedaHuespedes : 1;
            this.resultadosDisponibilidad = reservaService.consultarDisponibilidad(ci, co, huesp);
            this.busquedaEjecutada = true;

            agregarMensaje(
                    resultadosDisponibilidad.isEmpty() ? FacesMessage.SEVERITY_WARN : FacesMessage.SEVERITY_INFO,
                    "Consulta de Disponibilidad",
                    resultadosDisponibilidad.isEmpty()
                            ? "No se encontraron habitaciones disponibles para las fechas y huéspedes indicados."
                            : "Se encontraron " + resultadosDisponibilidad.size() + " opción(es) disponible(s)."
            );
        } catch (Exception e) {
            this.resultadosDisponibilidad = new ArrayList<>();
            this.busquedaEjecutada = true;
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error en Búsqueda", e.getMessage());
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
        if (SesionUsuario.esPersonalOperativo(obtenerUsuarioSesion())) {
            this.nuevaReserva.setIdHabitacion(item.getIdHabitacion());
        }
        cotizar();
    }

    public void cotizar() {
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckoutStr));
            BigDecimal totalExtras = reservaService.calcularCargoExtrasCatalogo(
                    nuevaReserva.getIdPaquete(),
                    parseServiciosSeleccionados(),
                    nuevaReserva.getPrecioServiciosExtra()
            );
            this.cotizacionActual = reservaService.calcularCotizacion(
                    nuevaReserva.getIdTipoHabitacion(), ci, co, totalExtras
            );
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Cotización Calculada",
                    "Estancia de " + cotizacionActual.getNoches() + " noche(s) - Total estimado: S/ " + cotizacionActual.getMontoTotal());
        } catch (Exception e) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Validación", e.getMessage());
        }
    }

    public void guardarReserva() {
        if (denegarSinSesion()) {
            return;
        }
        try {
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(fechaCheckoutStr));
            nuevaReserva.setFechaCheckin(ci);
            nuevaReserva.setFechaCheckout(co);

            UsuarioDTO sesion = obtenerUsuarioSesion();
            if (SesionUsuario.esPersonalOperativo(sesion)) {
                // La reserva queda a nombre del cliente elegido, nunca de una cuenta por defecto
                Integer idTitular = nuevaReserva.getIdCliente();
                if (idTitular == null || idTitular <= 0) {
                    throw new IllegalArgumentException("Debe seleccionar el cliente titular de la reserva.");
                }
                UsuarioDTO titular = usuarioDAO.findById(idTitular)
                        .filter(u -> SesionUsuario.esCliente(u) && "ACTIVO".equalsIgnoreCase(u.getEstado()))
                        .orElseThrow(() -> new IllegalArgumentException("El cliente seleccionado no existe o no está activo."));
                nuevaReserva.setNombreCliente(titular.getNombreCompleto());
            } else {
                nuevaReserva.setIdCliente(sesion.getIdUsuario());
                nuevaReserva.setNombreCliente(sesion.getNombreCompleto());
                nuevaReserva.setOrigen("WEB");
                nuevaReserva.setIdHabitacion(null);
            }

            ReservaDTO creada = reservaService.crearReservaConServicios(nuevaReserva, parseServiciosSeleccionados());
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Reserva Registrada",
                    "Código generado: " + creada.getCodigoReserva() + " por S/ " + creada.getMontoTotal());

            reiniciarFormulario();
            cargarDatos();
        } catch (Exception e) {
            LOGGER.warn("Error de validacion al crear reserva: {}", e.getMessage());
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error de Validación", e.getMessage());
        }
    }

    private List<Integer> parseServiciosSeleccionados() {
        List<Integer> ids = new ArrayList<>();
        if (serviciosSeleccionadosIds != null) {
            for (String raw : serviciosSeleccionadosIds) {
                if (StringUtils.isNotBlank(raw)) {
                    try {
                        int val = Integer.parseInt(raw.trim());
                        if (val > 0) {
                            ids.add(val);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return ids;
    }

    public void seleccionarParaEditar(ReservaDTO res) {
        if (res == null || !puedeOperarSobre(res, "Solo puede modificar sus propias reservas.")) {
            return;
        }
        ReservaDTO copia = new ReservaDTO();
        copia.setIdReserva(res.getIdReserva());
        copia.setCodigoReserva(res.getCodigoReserva());
        copia.setIdCliente(res.getIdCliente());
        copia.setNombreCliente(res.getNombreCliente());
        copia.setIdTipoHabitacion(res.getIdTipoHabitacion());
        copia.setIdHabitacion(res.getIdHabitacion());
        copia.setNumeroHuespedes(res.getNumeroHuespedes());
        copia.setPrecioServiciosExtra(res.getPrecioServiciosExtra());
        copia.setSolicitaFactura(res.getSolicitaFactura());
        copia.setComentarios(res.getComentarios());
        copia.setEstado(res.getEstado());
        this.reservaEnEdicion = copia;
        this.editCheckinStr = res.getFechaCheckin() != null ? res.getFechaCheckin().toString() : "";
        this.editCheckoutStr = res.getFechaCheckout() != null ? res.getFechaCheckout().toString() : "";
    }

    public void guardarModificacion() {
        if (reservaEnEdicion == null || reservaEnEdicion.getIdReserva() == null) {
            return;
        }
        if (denegarSinSesion()) {
            return;
        }
        try {
            UsuarioDTO sesion = obtenerUsuarioSesion();
            int idActor = sesion.getIdUsuario();
            boolean esStaff = SesionUsuario.esPersonalOperativo(sesion);
            LocalDate ci = LocalDate.parse(StringUtils.trimToEmpty(editCheckinStr));
            LocalDate co = LocalDate.parse(StringUtils.trimToEmpty(editCheckoutStr));

            ReservaDTO mod = reservaService.modificarReserva(
                    reservaEnEdicion.getIdReserva(),
                    reservaEnEdicion.getIdTipoHabitacion(),
                    esStaff ? reservaEnEdicion.getIdHabitacion() : null,
                    ci,
                    co,
                    reservaEnEdicion.getNumeroHuespedes() != null ? reservaEnEdicion.getNumeroHuespedes() : 1,
                    // Solo el personal operativo ajusta los cargos extra; el cliente conserva los contratados
                    esStaff ? reservaEnEdicion.getPrecioServiciosExtra() : null,
                    Boolean.TRUE.equals(reservaEnEdicion.getSolicitaFactura()),
                    reservaEnEdicion.getComentarios(),
                    idActor,
                    esStaff
            );
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Reserva Modificada",
                    "Reserva " + mod.getCodigoReserva() + " actualizada. Nuevo total: S/ " + mod.getMontoTotal());
            this.reservaEnEdicion = null;
            cargarDatos();
        } catch (Exception e) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error al Modificar", e.getMessage());
        }
    }

    public void cancelarEdicion() {
        this.reservaEnEdicion = null;
    }

    public void verDetalle(ReservaDTO res) {
        if (res == null || res.getIdReserva() == null) {
            return;
        }
        if (!puedeOperarSobre(res, "Solo puede consultar sus propias reservas.")) {
            return;
        }
        this.reservaDetalle = res;
        this.pagosDetalle = recepcionService.listarPagosPorReserva(res.getIdReserva());
        this.huespedesDetalle = recepcionService.listarHuespedesPorReserva(res.getIdReserva());
        this.serviciosDetalle = reservaService.listarServiciosDeReserva(res.getIdReserva());
    }

    public void cerrarDetalle() {
        this.reservaDetalle = null;
        this.pagosDetalle = new ArrayList<>();
        this.huespedesDetalle = new ArrayList<>();
        this.serviciosDetalle = new ArrayList<>();
    }

    public void descargarVoucherPdf(ReservaDTO res) {
        if (res == null) {
            return;
        }
        if (!puedeOperarSobre(res, "Solo puede descargar vouchers de sus propias reservas.")) {
            return;
        }
        try {
            UsuarioDTO cliente = res.getIdCliente() != null ? usuarioDAO.findById(res.getIdCliente()).orElse(null) : null;
            byte[] pdf = pdfService.generarVoucherReservaPdf(res, cliente);
            enviarPdfResponse(pdf, "Voucher_" + res.getCodigoReserva() + ".pdf");
        } catch (Exception e) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error PDF", e.getMessage());
        }
    }

    public void descargarBoletaPdf(ReservaDTO res) {
        if (res == null || res.getIdReserva() == null) {
            return;
        }
        if (!puedeOperarSobre(res, "Solo puede descargar comprobantes de sus propias reservas.")) {
            return;
        }
        try {
            UsuarioDTO cliente = res.getIdCliente() != null ? usuarioDAO.findById(res.getIdCliente()).orElse(null) : null;
            List<PagoDTO> pagos = recepcionService.listarPagosPorReserva(res.getIdReserva());
            EstanciaDTO est = recepcionService.buscarEstanciaPorReserva(res.getIdReserva()).orElse(null);
            byte[] pdf = pdfService.generarComprobantePdf(res, cliente, pagos, est, false, null, null, null);
            enviarPdfResponse(pdf, "Boleta_" + res.getCodigoReserva() + ".pdf");
        } catch (Exception e) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error PDF", e.getMessage());
        }
    }

    public void cancelar(ReservaDTO reserva) {
        if (reserva == null || reserva.getIdReserva() == null
                || !puedeOperarSobre(reserva, "Solo puede cancelar sus propias reservas.")) {
            return;
        }
        int idActor = obtenerUsuarioSesion().getIdUsuario();
        boolean ok = reservaService.cancelarReserva(reserva.getIdReserva(), idActor);
        if (ok) {
            cargarDatos();
            agregarMensaje(FacesMessage.SEVERITY_WARN, "Reserva Cancelada",
                    "La reserva " + reserva.getCodigoReserva() + " cambió a estado CANCELADA.");
        } else {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "No se pudo cancelar",
                    "La reserva " + reserva.getCodigoReserva() + " ya no admite cancelación en su estado actual.");
            cargarDatos();
        }
    }

    public void filtrar() {
        cargarDatos();
    }

    public void limpiarFiltros() {
        this.filtroEstado = "";
        this.filtroFechaDesdeStr = null;
        this.filtroFechaHastaStr = null;
        this.filtroTexto = null;
        cargarDatos();
    }

    public void exportarExcel() {
        if (!SesionUsuario.esPersonalOperativo(obtenerUsuarioSesion())) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Acceso Denegado (RBAC)",
                    "La exportación ejecutiva de reservas está reservada para Administración y Recepción.");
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
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Error Apache POI", "No se pudo exportar el reporte Excel.");
        }
    }

    private void enviarPdfResponse(byte[] pdfBytes, String filename) throws Exception {
        FacesContext fc = FacesContext.getCurrentInstance();
        ExternalContext ec = fc.getExternalContext();
        ec.responseReset();
        ec.setResponseContentType("application/pdf");
        ec.setResponseContentLength(pdfBytes.length);
        ec.setResponseHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        try (OutputStream out = ec.getResponseOutputStream()) {
            out.write(pdfBytes);
            out.flush();
        }
        fc.responseComplete();
    }

    private LocalDate parseOptionalDate(String raw) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private void agregarMensaje(FacesMessage.Severity sev, String resumen, String detalle) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(sev, resumen, detalle));
        }
    }

    private UsuarioDTO obtenerUsuarioSesion() {
        return SesionUsuario.actual();
    }

    private boolean esRolCliente(UsuarioDTO u) {
        return SesionUsuario.esCliente(u);
    }

    /** Niega la operacion cuando no hay un usuario autenticado. */
    private boolean denegarSinSesion() {
        if (obtenerUsuarioSesion() != null) {
            return false;
        }
        agregarMensaje(FacesMessage.SEVERITY_ERROR, "Sesión Requerida", "Inicie sesión para continuar.");
        return true;
    }

    /**
     * El personal operativo opera sobre cualquier reserva; el cliente solo sobre las suyas;
     * sin sesion no se opera sobre ninguna.
     */
    private boolean puedeOperarSobre(ReservaDTO res, String mensajeCliente) {
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion == null) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Sesión Requerida", "Inicie sesión para continuar.");
            return false;
        }
        if (SesionUsuario.esPersonalOperativo(sesion)) {
            return true;
        }
        if (res.getIdCliente() == null || res.getIdCliente() != sesion.getIdUsuario()) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Acceso Denegado", mensajeCliente);
            return false;
        }
        return true;
    }

    public List<ReservaDTO> getListaReservas() { return listaReservas; }
    public List<TipoHabitacionDTO> getListaTipos() { return listaTipos; }
    public List<HabitacionDTO> getHabitacionesDisponibles() { return habitacionesDisponibles; }
    public List<PaqueteDTO> getListaPaquetes() { return listaPaquetes; }
    public List<UsuarioDTO> getListaClientes() { return listaClientes; }
    public List<ServicioAdicionalDTO> getListaServiciosAdicionales() { return listaServiciosAdicionales; }
    public List<String> getServiciosSeleccionadosIds() { return serviciosSeleccionadosIds; }
    public void setServiciosSeleccionadosIds(List<String> serviciosSeleccionadosIds) { this.serviciosSeleccionadosIds = serviciosSeleccionadosIds; }
    public List<ReservaServicioDetalleDTO> getServiciosDetalle() { return serviciosDetalle; }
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
    public String getFiltroFechaDesdeStr() { return filtroFechaDesdeStr; }
    public void setFiltroFechaDesdeStr(String filtroFechaDesdeStr) { this.filtroFechaDesdeStr = filtroFechaDesdeStr; }
    public String getFiltroFechaHastaStr() { return filtroFechaHastaStr; }
    public void setFiltroFechaHastaStr(String filtroFechaHastaStr) { this.filtroFechaHastaStr = filtroFechaHastaStr; }
    public String getFiltroTexto() { return filtroTexto; }
    public void setFiltroTexto(String filtroTexto) { this.filtroTexto = filtroTexto; }
    public ReservaDTO getNuevaReserva() { return nuevaReserva; }
    public void setNuevaReserva(ReservaDTO nuevaReserva) { this.nuevaReserva = nuevaReserva; }
    public String getFechaCheckinStr() { return fechaCheckinStr; }
    public void setFechaCheckinStr(String fechaCheckinStr) { this.fechaCheckinStr = fechaCheckinStr; }
    public String getFechaCheckoutStr() { return fechaCheckoutStr; }
    public void setFechaCheckoutStr(String fechaCheckoutStr) { this.fechaCheckoutStr = fechaCheckoutStr; }
    public CotizacionDTO getCotizacionActual() { return cotizacionActual; }
    public ReservaDTO getReservaEnEdicion() { return reservaEnEdicion; }
    public String getEditCheckinStr() { return editCheckinStr; }
    public void setEditCheckinStr(String editCheckinStr) { this.editCheckinStr = editCheckinStr; }
    public String getEditCheckoutStr() { return editCheckoutStr; }
    public void setEditCheckoutStr(String editCheckoutStr) { this.editCheckoutStr = editCheckoutStr; }
    public ReservaDTO getReservaDetalle() { return reservaDetalle; }
    public List<PagoDTO> getPagosDetalle() { return pagosDetalle; }
    public List<HuespedEstanciaDTO> getHuespedesDetalle() { return huespedesDetalle; }
    public int getTotalReservas() { return totalReservas; }
    public int getPendientes() { return pendientes; }
    public int getConfirmadas() { return confirmadas; }
    public int getEnCheckin() { return enCheckin; }
    public BigDecimal getIngresosTotales() { return ingresosTotales; }
}
