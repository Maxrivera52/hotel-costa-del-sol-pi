package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.config.TransactionRunner;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.BloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.EstanciaDAO;
import com.utp.hotelcostadelsol.dao.HabitacionDAO;
import com.utp.hotelcostadelsol.dao.HuespedEstanciaDAO;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IBloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IEstanciaDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHuespedEstanciaDAO;
import com.utp.hotelcostadelsol.dao.IPagoDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.PagoDAO;
import com.utp.hotelcostadelsol.dao.ReservaDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.FormatoFecha;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.DatosComprobante;
import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Servicio de negocio para operaciones de Recepcion (Pagos/Saldos, Check-in, Check-out,
 * Huespedes Acompanantes y Auditoria) bajo transacciones JDBC atomicas.
 */
public class RecepcionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RecepcionService.class);

    private final IReservaDAO reservaDAO;
    private final IHabitacionDAO habitacionDAO;
    private final IEstanciaDAO estanciaDAO;
    private final IPagoDAO pagoDAO;
    private final IAuditoriaDAO auditoriaDAO;
    private final IHuespedEstanciaDAO huespedEstanciaDAO;
    private final IBloqueoHabitacionDAO bloqueoHabitacionDAO;
    private final IUsuarioDAO usuarioDAO;
    private final ComprobanteService comprobanteService;
    private final TransactionRunner transactionRunner;

    public RecepcionService() {
        this(new ReservaDAO(), new HabitacionDAO(), new EstanciaDAO(), new PagoDAO(),
                new AuditoriaDAO(), new HuespedEstanciaDAO(), new BloqueoHabitacionDAO(), new UsuarioDAO(),
                new ComprobanteService(), DatabaseConfig::executeInTransaction);
    }

    public RecepcionService(IReservaDAO reservaDAO, IHabitacionDAO habitacionDAO,
                            IEstanciaDAO estanciaDAO, IPagoDAO pagoDAO, IAuditoriaDAO auditoriaDAO) {
        this(reservaDAO, habitacionDAO, estanciaDAO, pagoDAO, auditoriaDAO,
                new HuespedEstanciaDAO(), new BloqueoHabitacionDAO(), new UsuarioDAO(),
                new ComprobanteService(), TransactionRunner::directExecute);
    }

    public RecepcionService(IReservaDAO reservaDAO, IHabitacionDAO habitacionDAO,
                            IEstanciaDAO estanciaDAO, IPagoDAO pagoDAO, IAuditoriaDAO auditoriaDAO,
                            IHuespedEstanciaDAO huespedEstanciaDAO, TransactionRunner transactionRunner) {
        this(reservaDAO, habitacionDAO, estanciaDAO, pagoDAO, auditoriaDAO, huespedEstanciaDAO,
                new BloqueoHabitacionDAO(), new UsuarioDAO(), new ComprobanteService(), transactionRunner);
    }

    public RecepcionService(IReservaDAO reservaDAO, IHabitacionDAO habitacionDAO,
                            IEstanciaDAO estanciaDAO, IPagoDAO pagoDAO, IAuditoriaDAO auditoriaDAO,
                            IHuespedEstanciaDAO huespedEstanciaDAO, IBloqueoHabitacionDAO bloqueoHabitacionDAO,
                            IUsuarioDAO usuarioDAO, ComprobanteService comprobanteService,
                            TransactionRunner transactionRunner) {
        this.reservaDAO = Preconditions.checkNotNull(reservaDAO, "IReservaDAO requerido");
        this.habitacionDAO = Preconditions.checkNotNull(habitacionDAO, "IHabitacionDAO requerido");
        this.estanciaDAO = Preconditions.checkNotNull(estanciaDAO, "IEstanciaDAO requerido");
        this.pagoDAO = Preconditions.checkNotNull(pagoDAO, "IPagoDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
        this.huespedEstanciaDAO = Preconditions.checkNotNull(huespedEstanciaDAO, "IHuespedEstanciaDAO requerido");
        this.bloqueoHabitacionDAO = Preconditions.checkNotNull(bloqueoHabitacionDAO, "IBloqueoHabitacionDAO requerido");
        this.usuarioDAO = Preconditions.checkNotNull(usuarioDAO, "IUsuarioDAO requerido");
        this.comprobanteService = Preconditions.checkNotNull(comprobanteService, "ComprobanteService requerido");
        this.transactionRunner = Preconditions.checkNotNull(transactionRunner, "TransactionRunner requerido");
    }

    /**
     * Calcula el saldo pendiente exacto de una reserva: (montoTotal + consumosAdicionales - pagosVerificados).
     */
    public BigDecimal calcularSaldoPendiente(int idReserva) {
        ReservaDTO reserva = reservaDAO.findById(idReserva)
                .orElseThrow(() -> new IllegalArgumentException("Reserva no encontrada con ID: " + idReserva));

        BigDecimal totalReserva = reserva.getMontoTotal() != null ? reserva.getMontoTotal() : BigDecimal.ZERO;
        BigDecimal consumos = estanciaDAO.findByReserva(idReserva)
                .map(EstanciaDTO::getConsumosAdicionales)
                .filter(c -> c != null && c.compareTo(BigDecimal.ZERO) > 0)
                .orElse(BigDecimal.ZERO);

        BigDecimal pagado = obtenerTotalPagado(idReserva);
        BigDecimal saldo = totalReserva.add(consumos).subtract(pagado);
        return saldo.compareTo(BigDecimal.ZERO) > 0 ? saldo : BigDecimal.ZERO;
    }

    public BigDecimal obtenerTotalPagado(int idReserva) {
        BigDecimal sum = pagoDAO.sumarPagosVerificados(idReserva);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    /**
     * Verifica y registra un pago asociado a una reserva emitiendo una Boleta de Venta (CU10 / RN07).
     */
    public PagoDTO verificarPago(int idReserva, BigDecimal monto, String metodoPago,
                                 String numeroOperacion, String comprobanteVoucher, int idRecepcionista) {
        return verificarPago(idReserva, monto, metodoPago, numeroOperacion, comprobanteVoucher,
                idRecepcionista, DatosComprobante.boleta());
    }

    /**
     * Verifica y registra un pago asociado a una reserva y, en la misma transaccion, emite y almacena
     * su comprobante (Boleta o Factura segun los datos indicados). Si la Factura no puede emitirse,
     * el pago tampoco se registra.
     */
    public PagoDTO verificarPago(int idReserva, BigDecimal monto, String metodoPago,
                                 String numeroOperacion, String comprobanteVoucher, int idRecepcionista,
                                 DatosComprobante datosComprobante) {
        DatosComprobante datos = datosComprobante != null ? datosComprobante : DatosComprobante.boleta();
        comprobanteService.validarDatos(datos);

        return transactionRunner.execute(() -> {
            ReservaDTO reserva = reservaDAO.findById(idReserva)
                    .orElseThrow(() -> new IllegalArgumentException("Reserva no encontrada con ID: " + idReserva));

            if ("CANCELADA".equalsIgnoreCase(reserva.getEstado())) {
                throw new IllegalStateException("No se puede registrar un pago sobre una reserva cancelada.");
            }

            if (monto != null) {
                Preconditions.checkArgument(monto.compareTo(BigDecimal.ZERO) > 0, "El importe del pago debe ser positivo.");
            }

            // El importe nunca supera lo que la reserva aun debe; en blanco se cobra exactamente el saldo.
            BigDecimal saldoPendiente = calcularSaldoPendiente(idReserva);
            if (saldoPendiente.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("La reserva " + reserva.getCodigoReserva()
                        + " no tiene saldo pendiente; no corresponde registrar otro pago.");
            }
            BigDecimal montoFinal = monto != null ? monto : saldoPendiente;
            Preconditions.checkArgument(montoFinal.compareTo(saldoPendiente) <= 0,
                    "El importe (S/ " + montoFinal + ") supera el saldo pendiente de la reserva (S/ " + saldoPendiente + ").");

            String cleanOperacion = StringUtils.trimToNull(numeroOperacion);
            if (cleanOperacion != null && pagoDAO.existeNumeroOperacion(cleanOperacion)) {
                throw new IllegalStateException("El número de operación '" + cleanOperacion + "' ya se encuentra registrado.");
            }

            PagoDTO pago = new PagoDTO();
            pago.setIdReserva(idReserva);
            pago.setCodigoReserva(reserva.getCodigoReserva());
            pago.setMonto(montoFinal);
            pago.setMetodoPago(StringUtils.defaultIfBlank(metodoPago, "EFECTIVO_VENTANILLA"));
            pago.setNumeroOperacion(cleanOperacion != null ? cleanOperacion : "OP-DIRECTO");
            pago.setComprobanteVoucher(StringUtils.defaultIfBlank(comprobanteVoucher, "VOUCHER-" + reserva.getCodigoReserva() + ".pdf"));
            pago.setEstadoPago("VERIFICADO");
            pago.setIdRecepcionista(idRecepcionista);
            pago.setFechaPago(LocalDateTime.now());

            PagoDTO guardado = pagoDAO.save(pago);
            comprobanteService.emitir(reserva, guardado, datos, idRecepcionista);

            if ("PENDIENTE".equalsIgnoreCase(reserva.getEstado())) {
                reservaDAO.updateEstado(idReserva, "CONFIRMADA");
            }

            BigDecimal saldoRestante = calcularSaldoPendiente(idReserva);
            registrarAuditoria(idRecepcionista, "RECEPCION", "VERIFICAR_PAGO",
                    "Pago verificado por S/ " + montoFinal + " (" + pago.getMetodoPago() + ") para reserva "
                            + reserva.getCodigoReserva() + ". Saldo pendiente: S/ " + saldoRestante);

            LOGGER.info("Pago verificado exitosamente para reserva {}", reserva.getCodigoReserva());
            return guardado;
        });
    }

    public EstanciaDTO registrarCheckin(int idReserva, int idHabitacion, String llaveAsignada, int idRecepcionista) {
        return registrarCheckin(idReserva, idHabitacion, llaveAsignada, idRecepcionista, List.of());
    }

    /**
     * Ejecuta el Check-in presencial validando estado CONFIRMADA, habitacion DISPONIBLE,
     * no solapamiento de fechas y registrando titular y acompanantes (CU11 / RN05 / RN08 / RI04).
     */
    public EstanciaDTO registrarCheckin(int idReserva, int idHabitacion, String llaveAsignada,
                                        int idRecepcionista, List<HuespedEstanciaDTO> acompanantes) {
        Preconditions.checkArgument(StringUtils.isNotBlank(llaveAsignada), "Debe indicar el codigo de llave RFID asignada");

        return transactionRunner.execute(() -> {
            ReservaDTO reserva = reservaDAO.findById(idReserva)
                    .orElseThrow(() -> new IllegalArgumentException("Reserva no encontrada con ID: " + idReserva));

            if (!"CONFIRMADA".equalsIgnoreCase(reserva.getEstado())) {
                String detalle = "PENDIENTE".equalsIgnoreCase(reserva.getEstado())
                        ? "Debe validar el pago de la reserva antes de registrar el Check-in."
                        : "Transición incompatible para Check-in: la reserva se encuentra en estado " + reserva.getEstado() + ".";
                throw new IllegalStateException(detalle);
            }

            LocalDate hoy = LocalDate.now();
            if (reserva.getFechaCheckout() != null && !hoy.isBefore(reserva.getFechaCheckout())) {
                throw new IllegalStateException("La estadía de la reserva " + reserva.getCodigoReserva()
                        + " terminó el " + FormatoFecha.corta(reserva.getFechaCheckout()) + "; ya no admite Check-in.");
            }

            HabitacionDTO habitacion = habitacionDAO.findById(idHabitacion)
                    .orElseThrow(() -> new IllegalArgumentException("Habitacion no encontrada con ID: " + idHabitacion));

            if (!habitacion.isActivo()) {
                throw new IllegalStateException("La habitación " + habitacion.getNumero() + " se encuentra desactivada.");
            }
            if (reserva.getIdTipoHabitacion() != null && habitacion.getIdTipo() != reserva.getIdTipoHabitacion()) {
                throw new IllegalStateException("La habitación " + habitacion.getNumero()
                        + " no pertenece a la categoría reservada (" + reserva.getNombreTipoHabitacion() + ").");
            }
            if (!"DISPONIBLE".equalsIgnoreCase(habitacion.getEstado())) {
                throw new IllegalStateException("La habitación " + habitacion.getNumero()
                        + " no está disponible (estado actual: " + habitacion.getEstado() + ").");
            }

            // Serializa la asignacion con las reservas concurrentes de la misma categoria
            reservaDAO.bloquearTipoHabitacion(habitacion.getIdTipo());

            // La ocupacion real va desde hoy (si el huesped llega antes) hasta la salida reservada
            LocalDate inicioOcupacion = (reserva.getFechaCheckin() == null || hoy.isBefore(reserva.getFechaCheckin()))
                    ? hoy : reserva.getFechaCheckin();
            if (bloqueoHabitacionDAO.existeBloqueoEnRango(idHabitacion, inicioOcupacion, reserva.getFechaCheckout())) {
                throw new IllegalStateException("La habitación " + habitacion.getNumero()
                        + " tiene un bloqueo programado durante la estadía.");
            }
            if (reservaDAO.existeSolapamientoHabitacion(idHabitacion, inicioOcupacion, reserva.getFechaCheckout(), idReserva)) {
                throw new IllegalStateException("La habitación " + habitacion.getNumero()
                        + " tiene otra reserva superpuesta en las fechas de estadía.");
            }

            List<HuespedEstanciaDTO> validAcompanantes = (acompanantes == null) ? List.of()
                    : acompanantes.stream()
                        .filter(a -> a != null && StringUtils.isNotBlank(a.getNombreCompleto())
                                && StringUtils.isNotBlank(a.getDocumentoNumero()))
                        .toList();

            int capacidadReserva = reserva.getNumeroHuespedes() != null ? reserva.getNumeroHuespedes() : 1;
            if (1 + validAcompanantes.size() > capacidadReserva) {
                throw new IllegalArgumentException("La cantidad total de huéspedes (" + (1 + validAcompanantes.size())
                        + ") supera el máximo declarado en la reserva (" + capacidadReserva + ").");
            }

            habitacionDAO.updateEstado(idHabitacion, "OCUPADA");
            reservaDAO.assignHabitacion(idReserva, idHabitacion, habitacion.getNumero());
            reservaDAO.updateEstado(idReserva, "CHECK_IN");

            EstanciaDTO estancia = new EstanciaDTO();
            estancia.setIdReserva(idReserva);
            estancia.setCodigoReserva(reserva.getCodigoReserva());
            estancia.setNombreHuesped(reserva.getNombreCliente());
            estancia.setNumeroHabitacion(habitacion.getNumero());
            estancia.setFechaHoraCheckin(LocalDateTime.now());
            estancia.setLlaveAsignada(StringUtils.trimToEmpty(llaveAsignada).toUpperCase());
            estancia.setConsumosAdicionales(BigDecimal.ZERO);
            estancia.setObservaciones("Check-in presencial verificado en recepcion");
            estancia.setIdRecepcionistaCheckin(idRecepcionista);

            EstanciaDTO guardada = estanciaDAO.save(estancia);
            if (guardada.getIdEstancia() != null && guardada.getIdEstancia() > 0) {
                // El titular se registra con el documento real de su cuenta
                UsuarioDTO cliente = reserva.getIdCliente() != null
                        ? usuarioDAO.findById(reserva.getIdCliente()).orElse(null) : null;
                boolean tieneDocumento = cliente != null && StringUtils.isNotBlank(cliente.getDocumentoNumero());
                HuespedEstanciaDTO titular = new HuespedEstanciaDTO(
                        null, guardada.getIdEstancia(),
                        StringUtils.defaultIfBlank(reserva.getNombreCliente(), "Titular"),
                        tieneDocumento ? StringUtils.defaultIfBlank(cliente.getDocumentoTipo(), "DNI") : "DNI",
                        tieneDocumento ? cliente.getDocumentoNumero().trim() : "SIN DOCUMENTO REGISTRADO",
                        true
                );
                huespedEstanciaDAO.save(titular);
                for (HuespedEstanciaDTO acomp : validAcompanantes) {
                    acomp.setIdEstancia(guardada.getIdEstancia());
                    acomp.setEsTitular(false);
                    huespedEstanciaDAO.save(acomp);
                }
            }

            registrarAuditoria(idRecepcionista, "RECEPCION", "CHECK_IN",
                    "Check-in realizado para reserva " + reserva.getCodigoReserva() + " en habitacion "
                            + habitacion.getNumero() + " (huéspedes registrados: " + (1 + validAcompanantes.size()) + ")");

            return guardada;
        });
    }

    /**
     * Ejecuta el Check-out del huesped validando estado CHECK_IN y actualizando saldo (CU11 / RN05 / RN08).
     */
    public boolean registrarCheckout(int idReserva, BigDecimal consumosAdicionales,
                                     String observaciones, int idRecepcionista) {
        return transactionRunner.execute(() -> {
            ReservaDTO reserva = reservaDAO.findById(idReserva)
                    .orElseThrow(() -> new IllegalArgumentException("Reserva no encontrada con ID: " + idReserva));

            if (!"CHECK_IN".equalsIgnoreCase(reserva.getEstado())) {
                throw new IllegalStateException("Solo se puede realizar Check-out de reservas en estado CHECK_IN.");
            }

            if (consumosAdicionales != null) {
                Preconditions.checkArgument(consumosAdicionales.compareTo(BigDecimal.ZERO) >= 0,
                        "Los consumos adicionales no pueden ser negativos.");
            }
            BigDecimal cargos = consumosAdicionales != null ? consumosAdicionales : BigDecimal.ZERO;

            estanciaDAO.registrarCheckout(idReserva, cargos, observaciones, idRecepcionista);

            if (reserva.getIdHabitacion() != null && reserva.getIdHabitacion() > 0) {
                habitacionDAO.updateEstado(reserva.getIdHabitacion(), "DISPONIBLE");
            }

            boolean ok = reservaDAO.updateEstado(idReserva, "FINALIZADA");
            BigDecimal saldoFinal = calcularSaldoPendiente(idReserva);

            registrarAuditoria(idRecepcionista, "RECEPCION", "CHECK_OUT",
                    "Check-out finalizado para reserva " + reserva.getCodigoReserva()
                            + " (Consumos extra: S/ " + cargos + ", Saldo pendiente: S/ " + saldoFinal + ")");

            return ok;
        });
    }

    public List<EstanciaDTO> listarEstancias() {
        return estanciaDAO.findAll();
    }

    public List<PagoDTO> listarPagos() {
        return pagoDAO.findAll();
    }

    public List<PagoDTO> listarPagosPorReserva(int idReserva) {
        return pagoDAO.findByReserva(idReserva);
    }

    public Optional<EstanciaDTO> buscarEstanciaPorReserva(int idReserva) {
        return estanciaDAO.findByReserva(idReserva);
    }

    public List<HuespedEstanciaDTO> listarHuespedesPorReserva(int idReserva) {
        return huespedEstanciaDAO.findByReserva(idReserva);
    }

    public List<AuditoriaDTO> listarAuditoriaReciente(int limit) {
        return auditoriaDAO.listarRecientes(limit);
    }

    private void registrarAuditoria(int idUsuario, String modulo, String accion, String descripcion) {
        AuditoriaDTO audit = new AuditoriaDTO();
        audit.setIdUsuario(idUsuario);
        audit.setModulo(modulo);
        audit.setAccion(accion);
        audit.setDescripcion(descripcion);
        auditoriaDAO.registrarEvento(audit);
    }
}
