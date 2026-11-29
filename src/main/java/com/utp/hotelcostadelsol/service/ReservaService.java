package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.config.TransactionRunner;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.BloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.HabitacionDAO;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IBloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IPaqueteDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.IReservaServicioDetalleDAO;
import com.utp.hotelcostadelsol.dao.IServicioAdicionalDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.PaqueteDAO;
import com.utp.hotelcostadelsol.dao.ReservaDAO;
import com.utp.hotelcostadelsol.dao.ReservaServicioDetalleDAO;
import com.utp.hotelcostadelsol.dao.ServicioAdicionalDAO;
import com.utp.hotelcostadelsol.dao.TipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.FormatoFecha;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.CotizacionDTO;
import com.utp.hotelcostadelsol.model.dto.DisponibilidadDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaServicioDetalleDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Servicio de negocio que orquesta la cotizacion dinamica, consulta de disponibilidad,
 * validacion de solapamientos/bloqueos/capacidad, modificacion e idempotencia de reservas.
 */
public class ReservaService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservaService.class);

    private final IReservaDAO reservaDAO;
    private final ITipoHabitacionDAO tipoHabitacionDAO;
    private final IHabitacionDAO habitacionDAO;
    private final IAuditoriaDAO auditoriaDAO;
    private final IBloqueoHabitacionDAO bloqueoHabitacionDAO;
    private final IPaqueteDAO paqueteDAO;
    private final IServicioAdicionalDAO servicioAdicionalDAO;
    private final IReservaServicioDetalleDAO reservaServicioDetalleDAO;
    private final TransactionRunner transactionRunner;

    public ReservaService() {
        this(new ReservaDAO(), new TipoHabitacionDAO(), new HabitacionDAO(), new AuditoriaDAO(),
                new BloqueoHabitacionDAO(), new PaqueteDAO(), new ServicioAdicionalDAO(),
                new ReservaServicioDetalleDAO(), DatabaseConfig::executeInTransaction);
    }

    public ReservaService(IReservaDAO reservaDAO, ITipoHabitacionDAO tipoHabitacionDAO,
                          IHabitacionDAO habitacionDAO, IAuditoriaDAO auditoriaDAO) {
        this(reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                new BloqueoHabitacionDAO(), new PaqueteDAO(), new ServicioAdicionalDAO(),
                new ReservaServicioDetalleDAO(), TransactionRunner::directExecute);
    }

    public ReservaService(IReservaDAO reservaDAO, ITipoHabitacionDAO tipoHabitacionDAO,
                          IHabitacionDAO habitacionDAO, IAuditoriaDAO auditoriaDAO,
                          TransactionRunner transactionRunner) {
        this(reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                new BloqueoHabitacionDAO(), new PaqueteDAO(), new ServicioAdicionalDAO(),
                new ReservaServicioDetalleDAO(), transactionRunner);
    }

    public ReservaService(IReservaDAO reservaDAO, ITipoHabitacionDAO tipoHabitacionDAO,
                          IHabitacionDAO habitacionDAO, IAuditoriaDAO auditoriaDAO,
                          IBloqueoHabitacionDAO bloqueoHabitacionDAO, TransactionRunner transactionRunner) {
        this(reservaDAO, tipoHabitacionDAO, habitacionDAO, auditoriaDAO,
                bloqueoHabitacionDAO, new PaqueteDAO(), new ServicioAdicionalDAO(),
                new ReservaServicioDetalleDAO(), transactionRunner);
    }

    public ReservaService(IReservaDAO reservaDAO, ITipoHabitacionDAO tipoHabitacionDAO,
                          IHabitacionDAO habitacionDAO, IAuditoriaDAO auditoriaDAO,
                          IBloqueoHabitacionDAO bloqueoHabitacionDAO, IPaqueteDAO paqueteDAO,
                          IServicioAdicionalDAO servicioAdicionalDAO,
                          IReservaServicioDetalleDAO reservaServicioDetalleDAO,
                          TransactionRunner transactionRunner) {
        this.reservaDAO = Preconditions.checkNotNull(reservaDAO, "IReservaDAO requerido");
        this.tipoHabitacionDAO = Preconditions.checkNotNull(tipoHabitacionDAO, "ITipoHabitacionDAO requerido");
        this.habitacionDAO = Preconditions.checkNotNull(habitacionDAO, "IHabitacionDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
        this.bloqueoHabitacionDAO = Preconditions.checkNotNull(bloqueoHabitacionDAO, "IBloqueoHabitacionDAO requerido");
        this.paqueteDAO = Preconditions.checkNotNull(paqueteDAO, "IPaqueteDAO requerido");
        this.servicioAdicionalDAO = Preconditions.checkNotNull(servicioAdicionalDAO, "IServicioAdicionalDAO requerido");
        this.reservaServicioDetalleDAO = Preconditions.checkNotNull(reservaServicioDetalleDAO, "IReservaServicioDetalleDAO requerido");
        this.transactionRunner = Preconditions.checkNotNull(transactionRunner, "TransactionRunner requerido");
    }

    /**
     * Calcula la cotizacion de alojamiento y servicios adicionales validando rangos de fechas.
     */
    public CotizacionDTO calcularCotizacion(int idTipoHabitacion, LocalDate checkin, LocalDate checkout,
                                            BigDecimal cargoServiciosExtra) {
        validarFechas(checkin, checkout);

        TipoHabitacionDTO tipo = tipoHabitacionDAO.findById(idTipoHabitacion)
                .orElseThrow(() -> new IllegalArgumentException("Tipo de habitacion no encontrado con ID: " + idTipoHabitacion));

        long noches = ChronoUnit.DAYS.between(checkin, checkout);
        BigDecimal precioBase = tipo.getPrecioBaseNoche();
        BigDecimal subtotalAlojamiento = precioBase.multiply(BigDecimal.valueOf(noches));
        BigDecimal extra = (cargoServiciosExtra != null && cargoServiciosExtra.compareTo(BigDecimal.ZERO) > 0)
                ? cargoServiciosExtra : BigDecimal.ZERO;
        BigDecimal total = subtotalAlojamiento.add(extra);

        LOGGER.info("Cotizacion generada: Tipo={} | Noches={} | Total=S/ {}", tipo.getNombre(), noches, total);
        return new CotizacionDTO(idTipoHabitacion, tipo.getNombre(), noches, precioBase, subtotalAlojamiento, extra, total);
    }

    /**
     * Consulta habitaciones disponibles excluyendo mantenimiento, inactivas, reservas solapadas y bloqueos (CU04 / RF05).
     */
    public List<DisponibilidadDTO> consultarDisponibilidad(LocalDate checkin, LocalDate checkout, int huespedes) {
        validarFechasNoPasadas(checkin, checkout);
        Preconditions.checkArgument(huespedes >= 1, "La cantidad de huespedes debe ser al menos 1.");

        long noches = ChronoUnit.DAYS.between(checkin, checkout);
        List<TipoHabitacionDTO> tiposCompatibles = tipoHabitacionDAO.findAll().stream()
                .filter(t -> t.isActivo() && t.getCapacidadMaxima() >= huespedes)
                .collect(Collectors.toList());

        if (tiposCompatibles.isEmpty()) {
            return List.of();
        }

        Set<Integer> habitacionesOcupadas = new HashSet<>(reservaDAO.findHabitacionesOcupadasEnRango(checkin, checkout));
        Set<Integer> habitacionesBloqueadas = new HashSet<>(bloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango(checkin, checkout));
        List<HabitacionDTO> todasHabitaciones = habitacionDAO.findAll();
        List<DisponibilidadDTO> disponibles = new ArrayList<>();

        for (TipoHabitacionDTO tipo : tiposCompatibles) {
            List<HabitacionDTO> operativasTipo = todasHabitaciones.stream()
                    .filter(h -> h.isActivo()
                            && h.getIdTipo() == tipo.getIdTipo()
                            && !"MANTENIMIENTO".equalsIgnoreCase(h.getEstado())
                            && !habitacionesBloqueadas.contains(h.getIdHabitacion()))
                    .collect(Collectors.toList());

            int solapadasTipo = reservaDAO.contarReservasSolapadasPorTipo(tipo.getIdTipo(), checkin, checkout, null);
            int cupoLibre = operativasTipo.size() - solapadasTipo;
            if (cupoLibre <= 0) {
                continue;
            }

            List<HabitacionDTO> libresFisicas = operativasTipo.stream()
                    .filter(h -> !habitacionesOcupadas.contains(h.getIdHabitacion()))
                    .limit(cupoLibre)
                    .collect(Collectors.toList());

            // Se cotiza con la tarifa base de la categoria, que es exactamente la que cobra
            // calcularCotizacion al registrar la reserva: lo ofrecido y lo cobrado coinciden.
            BigDecimal precioNoche = tipo.getPrecioBaseNoche();
            BigDecimal total = precioNoche.multiply(BigDecimal.valueOf(noches));
            for (HabitacionDTO hab : libresFisicas) {
                disponibles.add(new DisponibilidadDTO(
                        hab.getIdHabitacion(),
                        hab.getNumero(),
                        hab.getPiso(),
                        tipo.getIdTipo(),
                        tipo.getNombre(),
                        tipo.getDescripcion(),
                        tipo.getCapacidadMaxima(),
                        precioNoche,
                        noches,
                        total,
                        tipo.getImagenUrl()
                ));
            }
        }
        return disponibles;
    }

    /**
     * Calcula el cargo combinado de paquete especial (si aplica), servicios adicionales del catalogo y extras manuales.
     */
    public BigDecimal calcularCargoExtrasCatalogo(Integer idPaquete, List<Integer> idsServicios, BigDecimal cargoManual) {
        BigDecimal totalExtras = (cargoManual != null && cargoManual.compareTo(BigDecimal.ZERO) > 0)
                ? cargoManual : BigDecimal.ZERO;

        if (idPaquete != null && idPaquete > 0) {
            Optional<PaqueteDTO> paq = paqueteDAO.findById(idPaquete);
            if (paq.isPresent() && paq.get().getPrecio() != null) {
                totalExtras = totalExtras.add(paq.get().getPrecio());
            }
        }

        if (idsServicios != null && !idsServicios.isEmpty()) {
            for (Integer idSrv : idsServicios) {
                if (idSrv != null && idSrv > 0) {
                    Optional<ServicioAdicionalDTO> srv = servicioAdicionalDAO.findById(idSrv);
                    if (srv.isPresent() && srv.get().getPrecio() != null) {
                        totalExtras = totalExtras.add(srv.get().getPrecio());
                    }
                }
            }
        }
        return totalExtras;
    }

    /**
     * Registra una nueva reserva dentro de una transaccion atomica (CU05 / RF06 / RN01-RN03).
     */
    public ReservaDTO crearReserva(ReservaDTO reserva) {
        return crearReservaConServicios(reserva, List.of());
    }

    /**
     * Registra una nueva reserva junto con su paquete comercial opcional y detalle de servicios adicionales.
     */
    public ReservaDTO crearReservaConServicios(ReservaDTO reserva, List<Integer> idsServicios) {
        Preconditions.checkNotNull(reserva, "La reserva no puede ser nula");
        validarFechasNoPasadas(reserva.getFechaCheckin(), reserva.getFechaCheckout());
        Preconditions.checkArgument(reserva.getNumeroHuespedes() != null && reserva.getNumeroHuespedes() >= 1,
                "El numero de huespedes debe ser al menos 1");
        Preconditions.checkArgument(reserva.getIdTipoHabitacion() != null && reserva.getIdTipoHabitacion() > 0,
                "Debe seleccionar un tipo de habitacion valido");
        Preconditions.checkArgument(reserva.getIdCliente() != null && reserva.getIdCliente() > 0,
                "Debe seleccionar el cliente titular de la reserva.");

        // El calculo sobrescribe estos campos del formulario; si el registro falla se restauran
        // para que un reintento no vuelva a sumar paquete y servicios sobre el total anterior.
        final BigDecimal extraManualOriginal = reserva.getPrecioServiciosExtra();
        final String codigoOriginal = reserva.getCodigoReserva();
        try {
            return registrarReservaEnTransaccion(reserva, idsServicios);
        } catch (RuntimeException ex) {
            reserva.setPrecioServiciosExtra(extraManualOriginal);
            reserva.setCodigoReserva(codigoOriginal);
            throw ex;
        }
    }

    private ReservaDTO registrarReservaEnTransaccion(ReservaDTO reserva, List<Integer> idsServicios) {
        return transactionRunner.execute(() -> {
            if (StringUtils.isNotBlank(reserva.getClaveIdempotencia())) {
                Optional<ReservaDTO> existente = reservaDAO.findByClaveIdempotencia(reserva.getClaveIdempotencia());
                if (existente.isPresent()) {
                    LOGGER.info("Reintento idempotente detectado; retornando reserva existente {}", existente.get().getCodigoReserva());
                    return existente.get();
                }
            }

            TipoHabitacionDTO tipo = tipoHabitacionDAO.findById(reserva.getIdTipoHabitacion())
                    .orElseThrow(() -> new IllegalArgumentException("Tipo de habitacion no encontrado con ID: " + reserva.getIdTipoHabitacion()));

            Preconditions.checkArgument(reserva.getNumeroHuespedes() <= tipo.getCapacidadMaxima(),
                    "La cantidad de huéspedes excede la capacidad máxima de la categoría seleccionada (" + tipo.getCapacidadMaxima() + ").");

            // El bloqueo de la categoria se toma ANTES de contar el cupo: dos reservas simultaneas
            // del mismo tipo validan su disponibilidad una despues de otra (RN01).
            reservaDAO.bloquearTipoHabitacion(reserva.getIdTipoHabitacion());

            validarDisponibilidadSinSolapamiento(
                    reserva.getIdTipoHabitacion(), reserva.getIdHabitacion(),
                    reserva.getFechaCheckin(), reserva.getFechaCheckout(), null, reserva
            );

            List<ServicioAdicionalDTO> serviciosContratados = new ArrayList<>();
            BigDecimal montoServicios = BigDecimal.ZERO;
            if (idsServicios != null && !idsServicios.isEmpty()) {
                for (Integer idSrv : idsServicios) {
                    if (idSrv != null && idSrv > 0) {
                        ServicioAdicionalDTO srv = servicioAdicionalDAO.findById(idSrv)
                                .orElseThrow(() -> new IllegalArgumentException("Servicio adicional no encontrado con ID: " + idSrv));
                        serviciosContratados.add(srv);
                        montoServicios = montoServicios.add(srv.getPrecio() != null ? srv.getPrecio() : BigDecimal.ZERO);
                    }
                }
            }

            BigDecimal montoPaquete = BigDecimal.ZERO;
            if (reserva.getIdPaquete() != null && reserva.getIdPaquete() > 0) {
                PaqueteDTO paquete = paqueteDAO.findById(reserva.getIdPaquete())
                        .orElseThrow(() -> new IllegalArgumentException("Paquete comercial no encontrado con ID: " + reserva.getIdPaquete()));
                reserva.setTituloPaquete(paquete.getTitulo());
                montoPaquete = paquete.getPrecio() != null ? paquete.getPrecio() : BigDecimal.ZERO;
            } else {
                reserva.setIdPaquete(null);
                reserva.setTituloPaquete(null);
            }

            BigDecimal extraManual = (reserva.getPrecioServiciosExtra() != null && reserva.getPrecioServiciosExtra().compareTo(BigDecimal.ZERO) > 0)
                    ? reserva.getPrecioServiciosExtra() : BigDecimal.ZERO;
            BigDecimal extrasTotales = extraManual.add(montoPaquete).add(montoServicios);

            CotizacionDTO cot = calcularCotizacion(
                    reserva.getIdTipoHabitacion(),
                    reserva.getFechaCheckin(),
                    reserva.getFechaCheckout(),
                    extrasTotales
            );

            reserva.setNombreTipoHabitacion(cot.getNombreTipoHabitacion());
            reserva.setPrecioAlojamiento(cot.getSubtotalAlojamiento());
            reserva.setPrecioServiciosExtra(cot.getCargoServiciosExtra());
            reserva.setMontoTotal(cot.getMontoTotal());

            if (StringUtils.isBlank(reserva.getCodigoReserva())) {
                String sufijo = RandomStringUtils.randomAlphanumeric(6).toUpperCase();
                reserva.setCodigoReserva("WYN-2026-" + sufijo);
            }

            reserva.setNombreCliente(StringUtils.defaultIfBlank(reserva.getNombreCliente(), "Huesped Registrado"));
            reserva.setEstado(StringUtils.defaultIfBlank(reserva.getEstado(), "PENDIENTE"));
            reserva.setOrigen(StringUtils.defaultIfBlank(reserva.getOrigen(), "WEB"));

            ReservaDTO guardada = reservaDAO.save(reserva);

            for (ServicioAdicionalDTO srv : serviciosContratados) {
                BigDecimal precioUnit = srv.getPrecio() != null ? srv.getPrecio() : BigDecimal.ZERO;
                reservaServicioDetalleDAO.save(new ReservaServicioDetalleDTO(
                        null, guardada.getIdReserva(), srv.getIdServicio(), srv.getNombre(), 1, precioUnit, precioUnit
                ));
            }

            AuditoriaDTO audit = new AuditoriaDTO();
            audit.setIdUsuario(guardada.getIdCliente());
            audit.setModulo("RESERVAS");
            audit.setAccion("CREAR_RESERVA");
            audit.setDescripcion("Reserva " + guardada.getCodigoReserva() + " registrada por S/ " + guardada.getMontoTotal()
                    + (guardada.getTituloPaquete() != null ? " (Paquete: " + guardada.getTituloPaquete() + ")" : ""));
            auditoriaDAO.registrarEvento(audit);

            return guardada;
        });
    }

    public List<ReservaServicioDetalleDTO> listarServiciosDeReserva(int idReserva) {
        return reservaServicioDetalleDAO.findByReserva(idReserva);
    }

    /**
     * Modifica una reserva existente en estado PENDIENTE o CONFIRMADA, revalidando disponibilidad y tarifa.
     */
    public ReservaDTO modificarReserva(int idReserva, int idTipoHabitacion, Integer idHabitacion,
                                       LocalDate checkin, LocalDate checkout, int numeroHuespedes,
                                       BigDecimal precioServiciosExtra, boolean solicitaFactura,
                                       String comentarios, int idActor, boolean esPersonalOperativo) {
        Preconditions.checkArgument(idReserva > 0, "ID de reserva invalido.");
        validarFechasNoPasadas(checkin, checkout);
        Preconditions.checkArgument(numeroHuespedes >= 1, "El número de huéspedes debe ser al menos 1.");
        Preconditions.checkArgument(idTipoHabitacion > 0, "Debe seleccionar una categoría de habitación válida.");

        return transactionRunner.execute(() -> {
            ReservaDTO actual = reservaDAO.findById(idReserva)
                    .orElseThrow(() -> new IllegalArgumentException("Reserva no encontrada."));

            if (!esPersonalOperativo && (actual.getIdCliente() == null || actual.getIdCliente() != idActor)) {
                throw new IllegalStateException("No tiene permisos para modificar reservas de otro cliente.");
            }

            if (!"PENDIENTE".equalsIgnoreCase(actual.getEstado()) && !"CONFIRMADA".equalsIgnoreCase(actual.getEstado())) {
                throw new IllegalStateException("Solo se pueden modificar reservas en estado PENDIENTE o CONFIRMADA (actual: " + actual.getEstado() + ").");
            }

            TipoHabitacionDTO tipo = tipoHabitacionDAO.findById(idTipoHabitacion)
                    .orElseThrow(() -> new IllegalArgumentException("Categoría de habitación no encontrada."));

            Preconditions.checkArgument(numeroHuespedes <= tipo.getCapacidadMaxima(),
                    "La cantidad de huéspedes excede la capacidad máxima de la categoría (" + tipo.getCapacidadMaxima() + ").");

            // Bloqueo de las categorias involucradas (en orden de ID para evitar interbloqueos)
            // antes de validar el cupo, igual que al crear la reserva.
            int tipoAnterior = actual.getIdTipoHabitacion() != null ? actual.getIdTipoHabitacion() : idTipoHabitacion;
            reservaDAO.bloquearTipoHabitacion(Math.min(tipoAnterior, idTipoHabitacion));
            if (tipoAnterior != idTipoHabitacion) {
                reservaDAO.bloquearTipoHabitacion(Math.max(tipoAnterior, idTipoHabitacion));
            }

            Integer habObjetivo;
            if (esPersonalOperativo) {
                habObjetivo = (idHabitacion != null && idHabitacion > 0) ? idHabitacion : null;
            } else {
                // El cliente no elige habitacion: conserva la que le asigno recepcion mientras
                // siga siendo valida para la categoria y las fechas nuevas; si no, queda por asignar.
                habObjetivo = habitacionAsignadaSigueDisponible(actual, idTipoHabitacion, checkin, checkout)
                        ? actual.getIdHabitacion() : null;
            }
            validarDisponibilidadSinSolapamiento(idTipoHabitacion, habObjetivo, checkin, checkout, idReserva, actual);

            // Solo el personal operativo puede ajustar los cargos extra. El cliente conserva los
            // cargos ya contratados (paquete, servicios y extras), que no viajan desde su formulario.
            BigDecimal extrasVigentes = actual.getPrecioServiciosExtra() != null
                    ? actual.getPrecioServiciosExtra() : BigDecimal.ZERO;
            BigDecimal extrasAplicados = extrasVigentes;
            if (esPersonalOperativo && precioServiciosExtra != null) {
                Preconditions.checkArgument(precioServiciosExtra.compareTo(BigDecimal.ZERO) >= 0,
                        "Los cargos extra no pueden ser negativos.");
                extrasAplicados = precioServiciosExtra;
            }

            CotizacionDTO cot = calcularCotizacion(idTipoHabitacion, checkin, checkout, extrasAplicados);

            actual.setIdTipoHabitacion(idTipoHabitacion);
            actual.setNombreTipoHabitacion(cot.getNombreTipoHabitacion());
            actual.setIdHabitacion(habObjetivo);
            if (habObjetivo == null) {
                actual.setNumeroHabitacion("Sin asignar");
            }
            actual.setFechaCheckin(checkin);
            actual.setFechaCheckout(checkout);
            actual.setNumeroHuespedes(numeroHuespedes);
            actual.setSolicitaFactura(solicitaFactura);
            actual.setComentarios(StringUtils.trimToEmpty(comentarios));
            actual.setPrecioAlojamiento(cot.getSubtotalAlojamiento());
            actual.setPrecioServiciosExtra(cot.getCargoServiciosExtra());
            actual.setMontoTotal(cot.getMontoTotal());

            boolean ok = reservaDAO.updateReserva(actual);
            if (!ok) {
                throw new IllegalStateException("No se pudo actualizar la reserva en base de datos.");
            }

            AuditoriaDTO audit = new AuditoriaDTO();
            audit.setIdUsuario(idActor);
            audit.setModulo("RESERVAS");
            audit.setAccion("MODIFICAR_RESERVA");
            audit.setDescripcion("Reserva " + actual.getCodigoReserva() + " modificada (" + FormatoFecha.rango(checkin, checkout) + ", Total: S/ " + actual.getMontoTotal() + ")");
            auditoriaDAO.registrarEvento(audit);

            return actual;
        });
    }

    /**
     * Valida que la reserva quepa en la categoria y, si se indica una habitacion concreta, que esa
     * habitacion pertenezca a la categoria y este libre. El cupo de la categoria se comprueba siempre,
     * porque las reservas web no tienen habitacion asignada y tambien consumen una unidad del tipo.
     */
    private void validarDisponibilidadSinSolapamiento(int idTipoHabitacion, Integer idHabitacion,
                                                      LocalDate checkin, LocalDate checkout,
                                                      Integer excludeReservaId, ReservaDTO target) {
        if (idHabitacion != null && idHabitacion > 0) {
            HabitacionDTO hab = habitacionDAO.findById(idHabitacion)
                    .orElseThrow(() -> new IllegalArgumentException("La habitación seleccionada no existe."));
            Preconditions.checkArgument(hab.getIdTipo() == idTipoHabitacion,
                    "La habitación " + hab.getNumero() + " no pertenece a la categoría seleccionada.");
            Preconditions.checkState(hab.isActivo(), "La habitación seleccionada se encuentra desactivada.");
            Preconditions.checkState(!"MANTENIMIENTO".equalsIgnoreCase(hab.getEstado()),
                    "La habitacion seleccionada se encuentra en mantenimiento");
            if (bloqueoHabitacionDAO.existeBloqueoEnRango(idHabitacion, checkin, checkout)) {
                throw new IllegalStateException("La habitación seleccionada tiene un bloqueo programado en esas fechas.");
            }
            if (reservaDAO.existeSolapamientoHabitacion(idHabitacion, checkin, checkout, excludeReservaId)) {
                throw new IllegalStateException("Conflicto de fechas: la habitación seleccionada ya se encuentra reservada en ese rango.");
            }
            target.setNumeroHabitacion(hab.getNumero());
        }

        Set<Integer> bloqueadas = new HashSet<>(bloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango(checkin, checkout));
        List<HabitacionDTO> operativas = habitacionDAO.findByFiltro("", idTipoHabitacion).stream()
                .filter(h -> h.isActivo()
                        && !"MANTENIMIENTO".equalsIgnoreCase(h.getEstado())
                        && !bloqueadas.contains(h.getIdHabitacion()))
                .collect(Collectors.toList());
        int solapadas = reservaDAO.contarReservasSolapadasPorTipo(idTipoHabitacion, checkin, checkout, excludeReservaId);
        if (operativas.isEmpty() || solapadas >= operativas.size()) {
            throw new IllegalStateException("No hay habitaciones disponibles para esta categoría en las fechas seleccionadas.");
        }
    }

    /**
     * Indica si la habitacion que la reserva ya tiene asignada sigue siendo valida para la
     * categoria y fechas solicitadas (misma categoria, activa, sin mantenimiento, bloqueo ni solapamiento).
     */
    private boolean habitacionAsignadaSigueDisponible(ReservaDTO actual, int idTipoHabitacion,
                                                      LocalDate checkin, LocalDate checkout) {
        Integer idHabitacion = actual.getIdHabitacion();
        if (idHabitacion == null || idHabitacion <= 0) {
            return false;
        }
        Optional<HabitacionDTO> opt = habitacionDAO.findById(idHabitacion);
        if (opt.isEmpty()) {
            return false;
        }
        HabitacionDTO hab = opt.get();
        return hab.getIdTipo() == idTipoHabitacion
                && hab.isActivo()
                && !"MANTENIMIENTO".equalsIgnoreCase(hab.getEstado())
                && !bloqueoHabitacionDAO.existeBloqueoEnRango(idHabitacion, checkin, checkout)
                && !reservaDAO.existeSolapamientoHabitacion(idHabitacion, checkin, checkout, actual.getIdReserva());
    }

    /**
     * Cancela una reserva activa y registra el evento en auditoria.
     */
    public boolean cancelarReserva(int idReserva, int idUsuario) {
        Optional<ReservaDTO> opt = reservaDAO.findById(idReserva);
        if (opt.isEmpty()) {
            return false;
        }
        ReservaDTO r = opt.get();
        if ("CANCELADA".equalsIgnoreCase(r.getEstado()) || "FINALIZADA".equalsIgnoreCase(r.getEstado())
                || "CHECK_IN".equalsIgnoreCase(r.getEstado())) {
            LOGGER.warn("La reserva {} no puede cancelarse porque esta en estado {}", r.getCodigoReserva(), r.getEstado());
            return false;
        }

        boolean ok = reservaDAO.updateEstado(idReserva, "CANCELADA");
        if (ok) {
            AuditoriaDTO audit = new AuditoriaDTO();
            audit.setIdUsuario(idUsuario);
            audit.setModulo("RESERVAS");
            audit.setAccion("CANCELAR_RESERVA");
            audit.setDescripcion("Reserva " + r.getCodigoReserva() + " cancelada.");
            auditoriaDAO.registrarEvento(audit);
        }
        return ok;
    }

    public List<ReservaDTO> listarTodas() {
        return reservaDAO.findAll();
    }

    public List<ReservaDTO> listarPorEstado(String estado) {
        return reservaDAO.findByEstado(estado);
    }

    public List<ReservaDTO> buscarPorFiltros(String estado, LocalDate desde, LocalDate hasta,
                                             String textoBusqueda, Integer idCliente) {
        return reservaDAO.findByFiltros(estado, desde, hasta, textoBusqueda, idCliente);
    }

    public BigDecimal obtenerTotalIngresosActivos() {
        return reservaDAO.findAll().stream()
                .filter(r -> !"CANCELADA".equalsIgnoreCase(r.getEstado()))
                .map(r -> r.getMontoTotal() != null ? r.getMontoTotal() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, Integer> contarPorEstado() {
        int pendientes = 0;
        int confirmadas = 0;
        int enCheckin = 0;
        int finalizadas = 0;

        List<ReservaDTO> todas = reservaDAO.findAll();
        for (ReservaDTO r : todas) {
            String st = StringUtils.defaultString(r.getEstado());
            if ("PENDIENTE".equalsIgnoreCase(st)) pendientes++;
            else if ("CONFIRMADA".equalsIgnoreCase(st)) confirmadas++;
            else if ("CHECK_IN".equalsIgnoreCase(st)) enCheckin++;
            else if ("FINALIZADA".equalsIgnoreCase(st)) finalizadas++;
        }

        return ImmutableMap.of(
                "TOTAL", todas.size(),
                "PENDIENTE", pendientes,
                "CONFIRMADA", confirmadas,
                "CHECK_IN", enCheckin,
                "FINALIZADA", finalizadas
        );
    }

    private void validarFechas(LocalDate checkin, LocalDate checkout) {
        Preconditions.checkNotNull(checkin, "La fecha de check-in es obligatoria");
        Preconditions.checkNotNull(checkout, "La fecha de check-out es obligatoria");
        Preconditions.checkArgument(checkout.isAfter(checkin),
                "La fecha de check-out debe ser posterior a la fecha de check-in");
    }

    private void validarFechasNoPasadas(LocalDate checkin, LocalDate checkout) {
        validarFechas(checkin, checkout);
        Preconditions.checkArgument(!checkin.isBefore(LocalDate.now()),
                "La fecha de check-in no puede ser anterior a hoy.");
    }
}
