package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.config.PaginacionConfig;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.CotizacionDTO;
import com.utp.hotelcostadelsol.model.dto.DisponibilidadDTO;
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
import com.utp.hotelcostadelsol.service.ComprobanteService;
import com.utp.hotelcostadelsol.service.ExcelExportService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.IComprobantePdfService;
import com.utp.hotelcostadelsol.service.IReporteExportService;
import com.utp.hotelcostadelsol.service.RecepcionService;
import com.utp.hotelcostadelsol.service.ReservaService;
import com.utp.hotelcostadelsol.service.UsuarioService;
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
import java.util.Collections;
import java.util.HashMap;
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

    private List<ReservaDTO> listaReservas = new ArrayList<>();
    private final Paginador<ReservaDTO> paginadorReservas = new Paginador<>();
    private final Paginador<DisponibilidadDTO> paginadorDisponibilidad = new Paginador<>(PaginacionConfig.getCompactPageSize());
    private List<TipoHabitacionDTO> listaTipos = new ArrayList<>();
    private List<HabitacionDTO> habitacionesDisponibles = new ArrayList<>();
    private List<PaqueteDTO> listaPaquetes = new ArrayList<>();
    private List<ServicioAdicionalDTO> listaServiciosAdicionales = new ArrayList<>();
    private List<String> serviciosSeleccionadosIds = new ArrayList<>();
    /** Clientes activos entre los que el personal operativo elige al titular de la reserva. */
    private List<UsuarioDTO> listaClientes = new ArrayList<>();
    /** Comprobantes emitidos (boletas / facturas) agrupados por reserva, para ofrecer su descarga. */
    private Map<Integer, List<ComprobanteDTO>> comprobantesPorReserva = new HashMap<>();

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
    private BigDecimal ingresosTotales = BigDecimal.ZERO;

    private final ReservaService reservaService = new ReservaService();
    private final HabitacionService habitacionService = new HabitacionService();
    private final RecepcionService recepcionService = new RecepcionService();
    private final CatalogoComercialService catalogoService = new CatalogoComercialService();
    private final IReporteExportService exportService = new ExcelExportService();
    private final IComprobantePdfService pdfService = new ComprobantePdfService();
    private final ComprobanteService comprobanteService = new ComprobanteService();
    private final IUsuarioDAO usuarioDAO = new UsuarioDAO();
    private final UsuarioService usuarioService = new UsuarioService();

    @PostConstruct
    public void init() {
        this.busquedaCheckinStr = LocalDate.now().plusDays(1).toString();
        this.busquedaCheckoutStr = LocalDate.now().plusDays(3).toString();
        this.busquedaHuespedes = 1;
        reiniciarFormulario();
        preseleccionarPaqueteDesdeUrl();
        ErrorSistema.cargar(this::cargarDatos);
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
            this.paginadorReservas.reiniciar(Collections.emptyList());
            this.listaTipos = new ArrayList<>();
            this.habitacionesDisponibles = new ArrayList<>();
            this.listaPaquetes = new ArrayList<>();
            this.listaServiciosAdicionales = new ArrayList<>();
            this.listaClientes = new ArrayList<>();
            this.comprobantesPorReserva = new HashMap<>();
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
        this.paginadorReservas.actualizar(this.listaReservas);

        for (ReservaDTO r : this.listaReservas) {
            if (r.getIdReserva() != null) {
                try {
                    r.setMontoPagado(recepcionService.obtenerTotalPagado(r.getIdReserva()));
                    r.setSaldoPendiente(recepcionService.calcularSaldoPendiente(r.getIdReserva()));
                } catch (IllegalArgumentException ex) {
                    // Solo se tolera que la reserva ya no exista; una falla de base de datos debe avisarse
                    LOGGER.debug("No se pudo calcular saldo para reserva {}: {}", r.getIdReserva(), ex.getMessage());
                }
            }
        }

        Map<Integer, List<ComprobanteDTO>> porReserva = new HashMap<>();
        for (ComprobanteDTO comp : comprobanteService.listarVisiblesPara(sesion)) {
            porReserva.computeIfAbsent(comp.getIdReserva(), k -> new ArrayList<>()).add(comp);
        }
        this.comprobantesPorReserva = porReserva;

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
            LocalDate ci = ValidadorCampos.parsearFechaIso(busquedaCheckinStr, "fecha de check-in");
            LocalDate co = ValidadorCampos.parsearFechaIso(busquedaCheckoutStr, "fecha de check-out");
            int huesp = busquedaHuespedes != null ? busquedaHuespedes : 1;
            this.resultadosDisponibilidad = reservaService.consultarDisponibilidad(ci, co, huesp);
            this.paginadorDisponibilidad.reiniciar(this.resultadosDisponibilidad);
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
            this.paginadorDisponibilidad.reiniciar(Collections.emptyList());
            this.busquedaEjecutada = true;
            ErrorSistema.notificar("Error en Búsqueda", e);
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
            LocalDate ci = ValidadorCampos.parsearFechaIso(fechaCheckinStr, "fecha de check-in");
            LocalDate co = ValidadorCampos.parsearFechaIso(fechaCheckoutStr, "fecha de check-out");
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
            ErrorSistema.notificar("Validación", e);
        }
    }

    public void guardarReserva() {
        if (denegarSinSesion()) {
            return;
        }
        try {
            LocalDate ci = ValidadorCampos.parsearFechaIso(fechaCheckinStr, "fecha de check-in");
            LocalDate co = ValidadorCampos.parsearFechaIso(fechaCheckoutStr, "fecha de check-out");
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
            ErrorSistema.notificar("Error de Validación", e);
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
            LocalDate ci = ValidadorCampos.parsearFechaIso(editCheckinStr, "fecha de check-in");
            LocalDate co = ValidadorCampos.parsearFechaIso(editCheckoutStr, "fecha de check-out");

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
            ErrorSistema.notificar("Error al Modificar", e);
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
        // Primero se consulta todo: si una lectura falla, no queda una reserva con datos de otra
        List<PagoDTO> pagos = recepcionService.listarPagosPorReserva(res.getIdReserva());
        List<HuespedEstanciaDTO> huespedes = recepcionService.listarHuespedesPorReserva(res.getIdReserva());
        List<ReservaServicioDetalleDTO> servicios = reservaService.listarServiciosDeReserva(res.getIdReserva());
        this.reservaDetalle = res;
        this.pagosDetalle = pagos;
        this.huespedesDetalle = huespedes;
        this.serviciosDetalle = servicios;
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
            ErrorSistema.notificar("Error PDF", e);
        }
    }

    /**
     * Descarga el PDF de una boleta o factura ya emitida. El comprobante se vuelve a leer de la base de
     * datos y el servicio comprueba que pertenezca a una reserva del cliente (o que sea personal operativo).
     */
    public void descargarComprobantePdf(ComprobanteDTO comp) {
        if (comp == null || comp.getIdComprobante() == null || denegarSinSesion()) {
            return;
        }
        try {
            ComprobanteDTO almacenado = comprobanteService.obtenerParaDescarga(comp.getIdComprobante(), obtenerUsuarioSesion());
            byte[] pdf = pdfService.generarComprobantePdf(almacenado);
            enviarPdfResponse(pdf, (almacenado.isFactura() ? "Factura_" : "Boleta_") + almacenado.getNumeroCompleto() + ".pdf");
        } catch (Exception e) {
            ErrorSistema.notificar("Error PDF", e);
        }
    }

    /** Comprobantes emitidos para la reserva indicada (vacio si aun no registra pagos verificados). */
    public List<ComprobanteDTO> comprobantesDe(ReservaDTO res) {
        if (res == null || res.getIdReserva() == null) {
            return List.of();
        }
        return comprobantesPorReserva.getOrDefault(res.getIdReserva(), List.of());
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
        this.paginadorReservas.irAPagina(1);
    }

    public void limpiarFiltros() {
        this.filtroEstado = "";
        this.filtroFechaDesdeStr = null;
        this.filtroFechaHastaStr = null;
        this.filtroTexto = null;
        cargarDatos();
        this.paginadorReservas.irAPagina(1);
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
    public Paginador<ReservaDTO> getPaginadorReservas() { return paginadorReservas; }
    public Paginador<DisponibilidadDTO> getPaginadorDisponibilidad() { return paginadorDisponibilidad; }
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
