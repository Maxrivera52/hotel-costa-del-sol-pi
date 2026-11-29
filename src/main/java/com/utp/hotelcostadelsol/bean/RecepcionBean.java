package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.config.PaginacionConfig;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.DatosComprobante;
import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import com.utp.hotelcostadelsol.service.ComprobantePdfService;
import com.utp.hotelcostadelsol.service.ComprobanteService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.IComprobantePdfService;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Managed Bean (@ViewScoped) para el modulo de Recepcion: Pagos/Saldos,
 * Check-in con acompanantes, Check-out y Bitacora de Auditoria.
 */
@Named("recepcionBean")
@ViewScoped
public class RecepcionBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = LoggerFactory.getLogger(RecepcionBean.class);

    private List<ReservaDTO> reservasParaCheckin = new ArrayList<>();
    private List<ReservaDTO> reservasEnCheckin = new ArrayList<>();
    private List<ReservaDTO> reservasPendientesPago = new ArrayList<>();
    private List<HabitacionDTO> habitacionesDisponibles = new ArrayList<>();
    private List<EstanciaDTO> listaEstancias = new ArrayList<>();
    private List<PagoDTO> listaPagos = new ArrayList<>();
    private List<AuditoriaDTO> listaAuditoria = new ArrayList<>();
    private final Paginador<EstanciaDTO> paginadorEstancias = new Paginador<>();
    private final Paginador<PagoDTO> paginadorPagos = new Paginador<>();
    private final Paginador<AuditoriaDTO> paginadorAuditoria = new Paginador<>();
    /** Resumen de huespedes por reserva, precalculado al cargar para no consultar mientras se dibuja la tabla. */
    private Map<Integer, String> resumenHuespedes = new HashMap<>();
    /** Comprobante emitido por cada pago (clave: id del pago). */
    private Map<Integer, ComprobanteDTO> comprobantesPorPago = new HashMap<>();

    // Formulario Check-in + Acompanantes
    private Integer idReservaCheckin;
    private Integer idHabitacionCheckin;
    private String llaveAsignada = "KEY-RFID-201A";
    private String acompananteNombre;
    private String acompananteDocTipo = "DNI";
    private String acompananteDocNumero;
    private List<HuespedEstanciaDTO> acompanantesDraft = new ArrayList<>();

    // Formulario Check-out
    private Integer idReservaCheckout;
    private BigDecimal consumosAdicionales = BigDecimal.ZERO;
    private String observacionesCheckout = "Habitación entregada conforme sin daños";

    // Formulario Pago
    private Integer idReservaPago;
    private BigDecimal montoPago;
    private String metodoPago = "TARJETA_CREDITO";
    private String numeroOperacion;

    // Comprobante que se emite al registrar el pago (Boleta por defecto; Factura exige RUC y razon social)
    private String tipoComprobante = ComprobanteDTO.TIPO_BOLETA;
    private String facturaRuc;
    private String facturaRazonSocial;
    private String facturaDireccion;

    private final RecepcionService recepcionService = new RecepcionService();
    private final ReservaService reservaService = new ReservaService();
    private final HabitacionService habitacionService = new HabitacionService();
    private final IComprobantePdfService pdfService = new ComprobantePdfService();
    private final ComprobanteService comprobanteService = new ComprobanteService();

    @PostConstruct
    public void init() {
        ErrorSistema.cargar(this::cargarDatos);
    }

    public void cargarDatos() {
        if (!tieneRolPersonalOperativo()) {
            // Sin rol operativo no se expone ningun dato de recepcion (defensa adicional al filtro)
            this.reservasParaCheckin = new ArrayList<>();
            this.reservasEnCheckin = new ArrayList<>();
            this.reservasPendientesPago = new ArrayList<>();
            this.habitacionesDisponibles = new ArrayList<>();
            this.listaEstancias = new ArrayList<>();
            this.listaPagos = new ArrayList<>();
            this.listaAuditoria = new ArrayList<>();
            this.paginadorEstancias.reiniciar(Collections.emptyList());
            this.paginadorPagos.reiniciar(Collections.emptyList());
            this.paginadorAuditoria.reiniciar(Collections.emptyList());
            this.resumenHuespedes = new HashMap<>();
            this.comprobantesPorPago = new HashMap<>();
            return;
        }
        List<ReservaDTO> todas = reservaService.listarTodas();
        for (ReservaDTO r : todas) {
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

        // Check-in solo permite reservas en estado CONFIRMADA (RN05 / RN08)
        this.reservasParaCheckin = todas.stream()
                .filter(r -> "CONFIRMADA".equalsIgnoreCase(r.getEstado()))
                .collect(Collectors.toList());

        this.reservasEnCheckin = todas.stream()
                .filter(r -> "CHECK_IN".equalsIgnoreCase(r.getEstado()))
                .collect(Collectors.toList());

        // Se puede cobrar toda reserva no cancelada que aun tenga saldo, incluidas las FINALIZADAS
        // cuyo check-out dejo consumos por pagar. Las ya saldadas no se ofrecen para evitar cobros dobles.
        this.reservasPendientesPago = todas.stream()
                .filter(r -> !"CANCELADA".equalsIgnoreCase(r.getEstado())
                        && r.getSaldoPendiente() != null
                        && r.getSaldoPendiente().compareTo(BigDecimal.ZERO) > 0)
                .collect(Collectors.toList());

        this.habitacionesDisponibles = habitacionService.listarDisponibles();
        this.listaEstancias = recepcionService.listarEstancias();
        this.listaPagos = recepcionService.listarPagos();
        this.listaAuditoria = recepcionService.listarAuditoriaReciente(PaginacionConfig.getMaxAuditoriaReciente());
        this.paginadorEstancias.actualizar(this.listaEstancias);
        this.paginadorPagos.actualizar(this.listaPagos);
        this.paginadorAuditoria.actualizar(this.listaAuditoria);

        Map<Integer, String> resumen = new HashMap<>();
        for (EstanciaDTO est : this.listaEstancias) {
            if (est.getIdReserva() != null && est.getIdReserva() > 0) {
                resumen.put(est.getIdReserva(), describirHuespedes(est.getIdReserva()));
            }
        }
        this.resumenHuespedes = resumen;

        Map<Integer, ComprobanteDTO> porPago = new HashMap<>();
        for (ComprobanteDTO comp : comprobanteService.listarVisiblesPara(SesionUsuario.actual())) {
            porPago.put(comp.getIdPago(), comp);
        }
        this.comprobantesPorPago = porPago;
    }

    public void agregarAcompanante() {
        if (!tieneRolPersonalOperativo()) {
            return;
        }
        if (StringUtils.isAnyBlank(acompananteNombre, acompananteDocNumero)) {
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_WARN, "Acompañante", "Ingrese nombre completo y número de documento."));
            return;
        }
        acompanantesDraft.add(new HuespedEstanciaDTO(
                null, null,
                StringUtils.trimToEmpty(acompananteNombre),
                StringUtils.defaultIfBlank(acompananteDocTipo, "DNI"),
                StringUtils.trimToEmpty(acompananteDocNumero),
                false
        ));
        this.acompananteNombre = null;
        this.acompananteDocNumero = null;
    }

    public void eliminarAcompanante(HuespedEstanciaDTO item) {
        acompanantesDraft.remove(item);
    }

    public void procesarCheckin() {
        if (denegarSiNoEsPersonalOperativo()) {
            return;
        }
        try {
            if (idReservaCheckin == null || idHabitacionCheckin == null) {
                FacesContext.getCurrentInstance().addMessage(null,
                        new FacesMessage(FacesMessage.SEVERITY_WARN, "Atención", "Seleccione una reserva confirmada y una habitación disponible."));
                return;
            }
            if (StringUtils.isNoneBlank(acompananteNombre, acompananteDocNumero)) {
                agregarAcompanante();
            }

            EstanciaDTO est = recepcionService.registrarCheckin(
                    idReservaCheckin, idHabitacionCheckin, llaveAsignada, obtenerIdActor(), acompanantesDraft
            );
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_INFO, "Check-in Exitoso",
                            "Huésped instalado en habitación " + est.getNumeroHabitacion() + " con llave " + est.getLlaveAsignada()));
            this.idReservaCheckin = null;
            this.idHabitacionCheckin = null;
            this.acompanantesDraft.clear();
            cargarDatos();
        } catch (Exception e) {
            LOGGER.warn("Error al procesar check-in: {}", e.getMessage());
            ErrorSistema.notificar("Error en Check-in", e);
        }
    }

    public void procesarCheckout() {
        if (denegarSiNoEsPersonalOperativo()) {
            return;
        }
        try {
            if (idReservaCheckout == null) {
                FacesContext.getCurrentInstance().addMessage(null,
                        new FacesMessage(FacesMessage.SEVERITY_WARN, "Atención", "Seleccione una estancia activa para realizar el Check-out."));
                return;
            }
            boolean ok = recepcionService.registrarCheckout(idReservaCheckout, consumosAdicionales, observacionesCheckout, obtenerIdActor());
            if (ok) {
                BigDecimal saldoFinal = recepcionService.calcularSaldoPendiente(idReservaCheckout);
                FacesContext.getCurrentInstance().addMessage(null,
                        new FacesMessage(FacesMessage.SEVERITY_INFO, "Check-out Finalizado",
                                "La estancia fue cerrada y la habitación quedó DISPONIBLE. Saldo pendiente: S/ " + saldoFinal));
                this.idReservaCheckout = null;
                this.consumosAdicionales = BigDecimal.ZERO;
                cargarDatos();
            } else {
                // Sin este aviso el modal se cerraria como si la salida se hubiera registrado
                FacesContext.getCurrentInstance().addMessage(null,
                        new FacesMessage(FacesMessage.SEVERITY_ERROR, "Error en Check-out",
                                "No se pudo cerrar la estancia. Actualice la página y verifique el estado de la reserva."));
            }
        } catch (Exception e) {
            LOGGER.warn("Error al procesar check-out: {}", e.getMessage());
            ErrorSistema.notificar("Error en Check-out", e);
        }
    }

    public void procesarPago() {
        if (denegarSiNoEsPersonalOperativo()) {
            return;
        }
        try {
            if (idReservaPago == null) {
                FacesContext.getCurrentInstance().addMessage(null,
                        new FacesMessage(FacesMessage.SEVERITY_WARN, "Atención", "Seleccione una reserva para verificar su pago."));
                return;
            }
            DatosComprobante datos = new DatosComprobante(tipoComprobante, facturaRuc, facturaRazonSocial, facturaDireccion);
            PagoDTO pago = recepcionService.verificarPago(idReservaPago, montoPago, metodoPago, numeroOperacion, null,
                    obtenerIdActor(), datos);
            BigDecimal saldo = recepcionService.calcularSaldoPendiente(idReservaPago);
            this.montoPago = null;
            this.numeroOperacion = null;
            this.tipoComprobante = ComprobanteDTO.TIPO_BOLETA;
            this.facturaRuc = null;
            this.facturaRazonSocial = null;
            this.facturaDireccion = null;
            cargarDatos();

            ComprobanteDTO emitido = comprobantesPorPago.get(pago.getIdPago());
            String detalleComprobante = emitido != null
                    ? " Se emitió la " + (emitido.isFactura() ? "factura " : "boleta ") + emitido.getNumeroCompleto() + "."
                    : "";
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_INFO, "Pago Verificado",
                            "Pago registrado por S/ " + pago.getMonto() + " (" + pago.getMetodoPago() + ")."
                                    + detalleComprobante + " Saldo pendiente: S/ " + saldo));
        } catch (Exception e) {
            LOGGER.warn("Error al verificar pago: {}", e.getMessage());
            ErrorSistema.notificar("Error en Pago", e);
        }
    }

    public String obtenerResumenHuespedes(Integer idReserva) {
        if (idReserva == null) {
            return "-";
        }
        return resumenHuespedes.getOrDefault(idReserva, "-");
    }

    private String describirHuespedes(int idReserva) {
        List<HuespedEstanciaDTO> huespedes = recepcionService.listarHuespedesPorReserva(idReserva);
        if (huespedes == null || huespedes.isEmpty()) {
            return "Solo titular";
        }
        return huespedes.stream()
                .map(h -> h.getNombreCompleto() + " (" + h.getDocumentoNumero() + ")")
                .collect(Collectors.joining(", "));
    }

    /** Descarga el PDF de un comprobante ya emitido; se vuelve a leer de la base de datos por su identificador. */
    public void descargarComprobantePdf(ComprobanteDTO comp) {
        if (denegarSiNoEsPersonalOperativo() || comp == null || comp.getIdComprobante() == null) {
            return;
        }
        try {
            ComprobanteDTO almacenado = comprobanteService.obtenerParaDescarga(comp.getIdComprobante(), SesionUsuario.actual());
            byte[] pdf = pdfService.generarComprobantePdf(almacenado);
            String nombreArchivo = (almacenado.isFactura() ? "Factura_" : "Boleta_") + almacenado.getNumeroCompleto() + ".pdf";
            FacesContext fc = FacesContext.getCurrentInstance();
            ExternalContext ec = fc.getExternalContext();
            ec.responseReset();
            ec.setResponseContentType("application/pdf");
            ec.setResponseContentLength(pdf.length);
            ec.setResponseHeader("Content-Disposition", "attachment; filename=\"" + nombreArchivo + "\"");
            try (OutputStream out = ec.getResponseOutputStream()) {
                out.write(pdf);
                out.flush();
            }
            fc.responseComplete();
        } catch (Exception e) {
            ErrorSistema.notificar("Error Comprobante PDF", e);
        }
    }

    private boolean tieneRolPersonalOperativo() {
        return SesionUsuario.esPersonalOperativo(SesionUsuario.actual());
    }

    private boolean denegarSiNoEsPersonalOperativo() {
        if (tieneRolPersonalOperativo()) {
            return false;
        }
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Acceso Denegado (RBAC)",
                    "Solo el personal de Recepción o Administración puede realizar esta operación."));
        }
        return true;
    }

    /** Solo se invoca tras validar el rol operativo, por lo que siempre existe un usuario en sesion. */
    private int obtenerIdActor() {
        UsuarioDTO u = SesionUsuario.actual();
        if (u == null || u.getIdUsuario() <= 0) {
            throw new IllegalStateException("La sesión expiró. Inicie sesión nuevamente.");
        }
        return u.getIdUsuario();
    }

    public List<ReservaDTO> getReservasParaCheckin() { return reservasParaCheckin; }
    public List<ReservaDTO> getReservasEnCheckin() { return reservasEnCheckin; }
    public List<ReservaDTO> getReservasPendientesPago() { return reservasPendientesPago; }
    public List<HabitacionDTO> getHabitacionesDisponibles() { return habitacionesDisponibles; }
    public List<EstanciaDTO> getListaEstancias() { return listaEstancias; }
    public List<PagoDTO> getListaPagos() { return listaPagos; }
    public List<AuditoriaDTO> getListaAuditoria() { return listaAuditoria; }
    public Paginador<EstanciaDTO> getPaginadorEstancias() { return paginadorEstancias; }
    public Paginador<PagoDTO> getPaginadorPagos() { return paginadorPagos; }
    public Paginador<AuditoriaDTO> getPaginadorAuditoria() { return paginadorAuditoria; }
    public Integer getIdReservaCheckin() { return idReservaCheckin; }
    public void setIdReservaCheckin(Integer idReservaCheckin) { this.idReservaCheckin = idReservaCheckin; }
    public Integer getIdHabitacionCheckin() { return idHabitacionCheckin; }
    public void setIdHabitacionCheckin(Integer idHabitacionCheckin) { this.idHabitacionCheckin = idHabitacionCheckin; }
    public String getLlaveAsignada() { return llaveAsignada; }
    public void setLlaveAsignada(String llaveAsignada) { this.llaveAsignada = llaveAsignada; }
    public String getAcompananteNombre() { return acompananteNombre; }
    public void setAcompananteNombre(String acompananteNombre) { this.acompananteNombre = acompananteNombre; }
    public String getAcompananteDocTipo() { return acompananteDocTipo; }
    public void setAcompananteDocTipo(String acompananteDocTipo) { this.acompananteDocTipo = acompananteDocTipo; }
    public String getAcompananteDocNumero() { return acompananteDocNumero; }
    public void setAcompananteDocNumero(String acompananteDocNumero) { this.acompananteDocNumero = acompananteDocNumero; }
    public List<HuespedEstanciaDTO> getAcompanantesDraft() { return acompanantesDraft; }
    public Integer getIdReservaCheckout() { return idReservaCheckout; }
    public void setIdReservaCheckout(Integer idReservaCheckout) { this.idReservaCheckout = idReservaCheckout; }
    public BigDecimal getConsumosAdicionales() { return consumosAdicionales; }
    public void setConsumosAdicionales(BigDecimal consumosAdicionales) { this.consumosAdicionales = consumosAdicionales; }
    public String getObservacionesCheckout() { return observacionesCheckout; }
    public void setObservacionesCheckout(String observacionesCheckout) { this.observacionesCheckout = observacionesCheckout; }
    public Integer getIdReservaPago() { return idReservaPago; }
    public void setIdReservaPago(Integer idReservaPago) { this.idReservaPago = idReservaPago; }
    public BigDecimal getMontoPago() { return montoPago; }
    public void setMontoPago(BigDecimal montoPago) { this.montoPago = montoPago; }
    public String getMetodoPago() { return metodoPago; }
    public void setMetodoPago(String metodoPago) { this.metodoPago = metodoPago; }
    public String getNumeroOperacion() { return numeroOperacion; }
    public void setNumeroOperacion(String numeroOperacion) { this.numeroOperacion = numeroOperacion; }
    public Map<Integer, ComprobanteDTO> getComprobantesPorPago() { return comprobantesPorPago; }
    public String getTipoComprobante() { return tipoComprobante; }
    public void setTipoComprobante(String tipoComprobante) { this.tipoComprobante = tipoComprobante; }
    public String getFacturaRuc() { return facturaRuc; }
    public void setFacturaRuc(String facturaRuc) { this.facturaRuc = facturaRuc; }
    public String getFacturaRazonSocial() { return facturaRazonSocial; }
    public void setFacturaRazonSocial(String facturaRazonSocial) { this.facturaRazonSocial = facturaRazonSocial; }
    public String getFacturaDireccion() { return facturaDireccion; }
    public void setFacturaDireccion(String facturaDireccion) { this.facturaDireccion = facturaDireccion; }
}
