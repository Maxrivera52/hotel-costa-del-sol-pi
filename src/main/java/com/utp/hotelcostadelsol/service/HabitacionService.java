package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.BloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.HabitacionDAO;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IBloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.ReservaDAO;
import com.utp.hotelcostadelsol.dao.TipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.FormatoFecha;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Servicio de negocio para la gestion integral del inventario de habitaciones,
 * categorias/tarifas y bloqueos programados por fechas (CU08 / RF04 / RN09).
 */
public class HabitacionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(HabitacionService.class);
    private static final String CACHE_KEY_TIPOS = "CATALOGO_TIPOS_HABITACION";

    private final IHabitacionDAO habitacionDAO;
    private final ITipoHabitacionDAO tipoHabitacionDAO;
    private final IBloqueoHabitacionDAO bloqueoHabitacionDAO;
    private final IReservaDAO reservaDAO;
    private final IAuditoriaDAO auditoriaDAO;
    private final Cache<String, List<TipoHabitacionDTO>> catalogoCache;

    public HabitacionService() {
        this(new HabitacionDAO(), new TipoHabitacionDAO(), new BloqueoHabitacionDAO(),
                new ReservaDAO(), new AuditoriaDAO());
    }

    public HabitacionService(IHabitacionDAO habitacionDAO, ITipoHabitacionDAO tipoHabitacionDAO) {
        this(habitacionDAO, tipoHabitacionDAO, new BloqueoHabitacionDAO(), new ReservaDAO(), new AuditoriaDAO());
    }

    public HabitacionService(IHabitacionDAO habitacionDAO, ITipoHabitacionDAO tipoHabitacionDAO,
                             IBloqueoHabitacionDAO bloqueoHabitacionDAO, IReservaDAO reservaDAO,
                             IAuditoriaDAO auditoriaDAO) {
        this.habitacionDAO = Preconditions.checkNotNull(habitacionDAO, "IHabitacionDAO requerido");
        this.tipoHabitacionDAO = Preconditions.checkNotNull(tipoHabitacionDAO, "ITipoHabitacionDAO requerido");
        this.bloqueoHabitacionDAO = Preconditions.checkNotNull(bloqueoHabitacionDAO, "IBloqueoHabitacionDAO requerido");
        this.reservaDAO = Preconditions.checkNotNull(reservaDAO, "IReservaDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
        this.catalogoCache = CacheBuilder.newBuilder()
                .maximumSize(10)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();
    }

    public List<HabitacionDTO> listarTodas() {
        return habitacionDAO.findAll();
    }

    public List<HabitacionDTO> listarDisponibles() {
        return habitacionDAO.findAll().stream()
                .filter(h -> h.isActivo() && "DISPONIBLE".equalsIgnoreCase(h.getEstado()))
                .collect(Collectors.toList());
    }

    public List<HabitacionDTO> listarPorFiltro(String estado, Integer idTipo) {
        return habitacionDAO.findByFiltro(StringUtils.trimToEmpty(estado), idTipo);
    }

    /**
     * Obtiene el catalogo activo de tipos de habitacion utilizando la cache de Google Guava.
     */
    public List<TipoHabitacionDTO> listarTipos() {
        List<TipoHabitacionDTO> cached = catalogoCache.getIfPresent(CACHE_KEY_TIPOS);
        if (CollectionUtils.isNotEmpty(cached)) {
            return cached;
        }
        List<TipoHabitacionDTO> loaded = tipoHabitacionDAO.findAll();
        if (CollectionUtils.isNotEmpty(loaded)) {
            catalogoCache.put(CACHE_KEY_TIPOS, loaded);
        }
        return loaded;
    }

    public List<TipoHabitacionDTO> listarTodosTipos() {
        return tipoHabitacionDAO.findAllIncludingInactive();
    }

    public boolean registrarHabitacion(HabitacionDTO h) {
        return registrarHabitacion(h, 1);
    }

    public boolean registrarHabitacion(HabitacionDTO h, int idActor) {
        if (h == null || StringUtils.isBlank(h.getNumero())) {
            LOGGER.warn("Intento de registrar habitacion con numero vacio.");
            return false;
        }
        String numeroLimpio = StringUtils.trimToEmpty(h.getNumero());
        if (habitacionDAO.existsByNumero(numeroLimpio, null)) {
            throw new IllegalArgumentException("Ya existe una habitación registrada con el número " + numeroLimpio + ".");
        }
        Preconditions.checkArgument(h.getPiso() >= 1, "El piso de la habitación debe ser al menos 1.");
        Preconditions.checkArgument(h.getPrecioPorNoche() != null && h.getPrecioPorNoche().compareTo(BigDecimal.ZERO) > 0,
                "El precio por noche debe ser mayor a cero.");

        h.setNumero(numeroLimpio);
        h.setEstado(StringUtils.defaultIfBlank(h.getEstado(), "DISPONIBLE").toUpperCase());
        h.setActivo(true);
        boolean saved = habitacionDAO.save(h);
        if (saved) {
            registrarAuditoria(idActor, "CREAR_HABITACION",
                    "Habitación " + h.getNumero() + " registrada (Piso " + h.getPiso() + ", S/ " + h.getPrecioPorNoche() + ")");
        }
        return saved;
    }

    public boolean actualizarHabitacion(HabitacionDTO h, int idActor) {
        Preconditions.checkNotNull(h, "Habitación requerida.");
        Preconditions.checkArgument(h.getIdHabitacion() > 0, "ID de habitación inválido.");
        String numeroLimpio = StringUtils.trimToEmpty(h.getNumero());
        Preconditions.checkArgument(StringUtils.isNotBlank(numeroLimpio), "El número de habitación es obligatorio.");
        Preconditions.checkArgument(h.getPiso() >= 1, "El piso de la habitación debe ser al menos 1.");
        Preconditions.checkArgument(h.getPrecioPorNoche() != null && h.getPrecioPorNoche().compareTo(BigDecimal.ZERO) > 0,
                "El precio por noche debe ser mayor a cero.");

        if (habitacionDAO.existsByNumero(numeroLimpio, h.getIdHabitacion())) {
            throw new IllegalArgumentException("El número de habitación " + numeroLimpio + " ya está asignado a otra unidad.");
        }

        h.setNumero(numeroLimpio);
        boolean ok = habitacionDAO.update(h);
        if (ok) {
            registrarAuditoria(idActor, "EDITAR_HABITACION",
                    "Habitación ID=" + h.getIdHabitacion() + " (" + h.getNumero() + ") actualizada a tarifa S/ " + h.getPrecioPorNoche());
        }
        return ok;
    }

    public boolean cambiarActivoHabitacion(int idHabitacion, boolean activo, int idActor) {
        Preconditions.checkArgument(idHabitacion > 0, "ID de habitación inválido.");
        HabitacionDTO actual = habitacionDAO.findById(idHabitacion)
                .orElseThrow(() -> new IllegalArgumentException("Habitación no encontrada."));

        if (!activo && "OCUPADA".equalsIgnoreCase(actual.getEstado())) {
            throw new IllegalStateException("No se puede desactivar una habitación que se encuentra actualmente OCUPADA.");
        }

        boolean ok = habitacionDAO.updateActivo(idHabitacion, activo);
        if (ok) {
            registrarAuditoria(idActor, "CAMBIAR_ACTIVO_HABITACION",
                    "Habitación " + actual.getNumero() + (activo ? " activada" : " desactivada") + " conservando historial.");
        }
        return ok;
    }

    public boolean actualizarEstado(int idHabitacion, String nuevoEstado) {
        return actualizarEstado(idHabitacion, nuevoEstado, 1);
    }

    public boolean actualizarEstado(int idHabitacion, String nuevoEstado, int idActor) {
        Preconditions.checkArgument(idHabitacion > 0, "El ID de habitacion debe ser positivo");
        Preconditions.checkArgument(StringUtils.isNotBlank(nuevoEstado), "El nuevo estado es obligatorio");
        String norm = nuevoEstado.trim().toUpperCase();
        // OCUPADA solo la asigna el Check-in; manualmente solo se libera o se envia a mantenimiento
        Preconditions.checkArgument("DISPONIBLE".equals(norm) || "MANTENIMIENTO".equals(norm),
                "Estado no permitido: una habitación solo puede marcarse manualmente como DISPONIBLE o MANTENIMIENTO.");

        boolean huespedAlojado = reservaDAO.findByEstado("CHECK_IN").stream()
                .anyMatch(r -> r.getIdHabitacion() != null && r.getIdHabitacion() == idHabitacion);
        if (huespedAlojado) {
            throw new IllegalStateException("La habitación tiene un huésped alojado; su estado solo cambia al registrar el Check-out.");
        }

        boolean ok = habitacionDAO.updateEstado(idHabitacion, norm);
        if (ok) {
            registrarAuditoria(idActor, "CAMBIAR_ESTADO_HABITACION",
                    "Habitación ID=" + idHabitacion + " cambió a estado " + norm);
        }
        return ok;
    }

    /**
     * Crea o actualiza una categoria de habitacion e invalida la cache Guava.
     */
    public TipoHabitacionDTO guardarTipoHabitacion(TipoHabitacionDTO tipo, int idActor) {
        Preconditions.checkNotNull(tipo, "TipoHabitacionDTO requerido.");
        String cleanCodigo = StringUtils.trimToEmpty(tipo.getCodigo()).toLowerCase();
        String cleanNombre = StringUtils.trimToEmpty(tipo.getNombre());

        Preconditions.checkArgument(StringUtils.isNotBlank(cleanCodigo), "El código de categoría es obligatorio.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanNombre), "El nombre de categoría es obligatorio.");
        Preconditions.checkArgument(tipo.getPrecioBaseNoche() != null && tipo.getPrecioBaseNoche().compareTo(BigDecimal.ZERO) > 0,
                "La tarifa base por noche debe ser positiva.");
        Preconditions.checkArgument(tipo.getCapacidadMaxima() >= 1,
                "La capacidad máxima debe ser al menos 1 huésped.");

        Integer excludeId = tipo.getIdTipo() > 0 ? tipo.getIdTipo() : null;
        if (tipoHabitacionDAO.existsByCodigo(cleanCodigo, excludeId)) {
            throw new IllegalArgumentException("Ya existe una categoría con el código '" + cleanCodigo + "'.");
        }

        tipo.setCodigo(cleanCodigo);
        tipo.setNombre(cleanNombre);

        TipoHabitacionDTO resultado;
        if (tipo.getIdTipo() > 0) {
            boolean updated = tipoHabitacionDAO.update(tipo);
            if (!updated) {
                throw new IllegalStateException("No se pudo actualizar la categoría de habitación.");
            }
            resultado = tipo;
            registrarAuditoria(idActor, "EDITAR_TIPO_HABITACION",
                    "Categoría '" + tipo.getNombre() + "' actualizada (S/ " + tipo.getPrecioBaseNoche() + ")");
        } else {
            tipo.setActivo(true);
            resultado = tipoHabitacionDAO.save(tipo);
            registrarAuditoria(idActor, "CREAR_TIPO_HABITACION",
                    "Categoría '" + tipo.getNombre() + "' creada (S/ " + tipo.getPrecioBaseNoche() + ")");
        }

        catalogoCache.invalidateAll();
        return resultado;
    }

    /**
     * Programa un bloqueo por fechas validando que no exista ninguna reserva vigente superpuesta (CU08).
     */
    public BloqueoHabitacionDTO programarBloqueo(int idHabitacion, LocalDate fechaInicio, LocalDate fechaFin,
                                                 String motivo, int idActor) {
        Preconditions.checkArgument(idHabitacion > 0, "Debe seleccionar una habitación.");
        Preconditions.checkNotNull(fechaInicio, "La fecha de inicio es obligatoria.");
        Preconditions.checkNotNull(fechaFin, "La fecha de fin es obligatoria.");
        Preconditions.checkArgument(fechaFin.isAfter(fechaInicio),
                "La fecha de fin del bloqueo debe ser posterior a la fecha de inicio.");
        String cleanMotivo = StringUtils.trimToEmpty(motivo);
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanMotivo), "Debe indicar el motivo del bloqueo.");

        HabitacionDTO hab = habitacionDAO.findById(idHabitacion)
                .orElseThrow(() -> new IllegalArgumentException("Habitación no encontrada."));

        if (reservaDAO.existeSolapamientoHabitacion(idHabitacion, fechaInicio, fechaFin, null)) {
            throw new IllegalStateException("No se puede bloquear la habitación " + hab.getNumero()
                    + " porque existe una reserva vigente en el intervalo indicado.");
        }

        // Las reservas web no tienen habitacion asignada pero ocupan una unidad de la categoria:
        // el bloqueo solo procede si las habitaciones restantes alcanzan para todas ellas.
        Set<Integer> yaBloqueadas = new HashSet<>(bloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango(fechaInicio, fechaFin));
        long restantes = habitacionDAO.findAll().stream()
                .filter(h -> h.getIdTipo() == hab.getIdTipo()
                        && h.getIdHabitacion() != idHabitacion
                        && h.isActivo()
                        && !"MANTENIMIENTO".equalsIgnoreCase(h.getEstado())
                        && !yaBloqueadas.contains(h.getIdHabitacion()))
                .count();
        int reservasCategoria = reservaDAO.contarReservasSolapadasPorTipo(hab.getIdTipo(), fechaInicio, fechaFin, null);
        if (reservasCategoria > restantes) {
            throw new IllegalStateException("No se puede bloquear la habitación " + hab.getNumero()
                    + ": la categoría tiene " + reservasCategoria + " reserva(s) vigente(s) en esas fechas y solo quedarían "
                    + restantes + " habitación(es) operativa(s).");
        }

        BloqueoHabitacionDTO bloqueo = new BloqueoHabitacionDTO();
        bloqueo.setIdHabitacion(idHabitacion);
        bloqueo.setNumeroHabitacion(hab.getNumero());
        bloqueo.setFechaInicio(fechaInicio);
        bloqueo.setFechaFin(fechaFin);
        bloqueo.setMotivo(cleanMotivo);
        bloqueo.setIdUsuarioRegistro(idActor);

        BloqueoHabitacionDTO guardado = bloqueoHabitacionDAO.save(bloqueo);
        registrarAuditoria(idActor, "PROGRAMAR_BLOQUEO",
                "Bloqueo programado para Hab. " + hab.getNumero() + " del " + FormatoFecha.rango(fechaInicio, fechaFin) + ": " + cleanMotivo);
        return guardado;
    }

    public boolean desactivarBloqueo(int idBloqueo, int idActor) {
        Preconditions.checkArgument(idBloqueo > 0, "ID de bloqueo inválido.");
        boolean ok = bloqueoHabitacionDAO.desactivar(idBloqueo);
        if (ok) {
            registrarAuditoria(idActor, "LEVANTAR_BLOQUEO", "Bloqueo ID=" + idBloqueo + " desactivado.");
        }
        return ok;
    }

    public List<BloqueoHabitacionDTO> listarBloqueosActivos() {
        return bloqueoHabitacionDAO.findActivos();
    }

    public Map<String, Integer> obtenerResumenEstados() {
        return habitacionDAO.contarPorEstado();
    }

    private void registrarAuditoria(int idActor, String accion, String descripcion) {
        AuditoriaDTO audit = new AuditoriaDTO();
        audit.setIdUsuario(idActor);
        audit.setModulo("HABITACIONES");
        audit.setAccion(accion);
        audit.setDescripcion(descripcion);
        auditoriaDAO.registrarEvento(audit);
    }
}
