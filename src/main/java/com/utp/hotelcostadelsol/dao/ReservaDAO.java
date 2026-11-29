package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Implementacion DAO para la gestion de Reservas sobre PostgreSQL.
 * Incluye validacion de solapamientos de fechas, bloqueo pesimista transaccional e idempotencia.
 */
public class ReservaDAO implements IReservaDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservaDAO.class);

    private static final String SELECT_RESERVA =
            "SELECT r.id_reserva, r.codigo_reserva, r.id_cliente, u.nombre_completo AS nombre_cliente, " +
            "       r.id_tipo_habitacion, th.nombre AS nombre_tipo, r.id_habitacion, " +
            "       COALESCE(h.numero, 'Sin asignar') AS numero_habitacion, " +
            "       r.id_paquete, p.titulo AS titulo_paquete, " +
            "       r.fecha_checkin, r.fecha_checkout, r.numero_huespedes, r.solicita_factura, " +
            "       r.comentarios, r.precio_alojamiento, r.precio_servicios_extra, r.monto_total, " +
            "       r.estado, r.origen, r.clave_idempotencia, r.fecha_creacion " +
            "FROM reservas r " +
            "JOIN usuarios u ON r.id_cliente = u.id_usuario " +
            "JOIN tipos_habitacion th ON r.id_tipo_habitacion = th.id_tipo " +
            "LEFT JOIN habitaciones h ON r.id_habitacion = h.id_habitacion " +
            "LEFT JOIN paquetes p ON r.id_paquete = p.id_paquete ";

    @Override
    public List<ReservaDTO> findAll() {
        List<ReservaDTO> list = new ArrayList<>();
        String sql = SELECT_RESERVA + "ORDER BY r.fecha_creacion DESC, r.id_reserva DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar reservas desde PostgreSQL", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public Optional<ReservaDTO> findById(int idReserva) {
        // Consulta por clave primaria: evita cargar toda la tabla por cada reserva consultada
        String sql = SELECT_RESERVA + "WHERE r.id_reserva = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar reserva", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<ReservaDTO> findByCodigo(String codigoReserva) {
        if (StringUtils.isBlank(codigoReserva)) {
            return Optional.empty();
        }
        String clean = StringUtils.trimToEmpty(codigoReserva);
        return findAll().stream()
                .filter(r -> StringUtils.equalsIgnoreCase(r.getCodigoReserva(), clean))
                .findFirst();
    }

    @Override
    public Optional<ReservaDTO> findByClaveIdempotencia(String claveIdempotencia) {
        if (StringUtils.isBlank(claveIdempotencia)) {
            return Optional.empty();
        }
        String clean = StringUtils.trimToEmpty(claveIdempotencia);
        String sql = SELECT_RESERVA + "WHERE r.clave_idempotencia = ? LIMIT 1";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clean);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar reserva por clave de idempotencia", e);
        }
        return Optional.empty();
    }

    @Override
    public List<ReservaDTO> findByEstado(String estado) {
        if (StringUtils.isBlank(estado)) {
            return findAll();
        }
        String clean = StringUtils.trimToEmpty(estado);
        return findAll().stream()
                .filter(r -> StringUtils.equalsIgnoreCase(r.getEstado(), clean))
                .collect(Collectors.toList());
    }

    @Override
    public List<ReservaDTO> findByFiltros(String estado, LocalDate desde, LocalDate hasta, String textoBusqueda, Integer idCliente) {
        String cleanEstado = StringUtils.trimToEmpty(estado);
        String cleanTexto = StringUtils.trimToEmpty(textoBusqueda);

        return findAll().stream()
                .filter(r -> cleanEstado.isEmpty() || StringUtils.equalsIgnoreCase(r.getEstado(), cleanEstado))
                .filter(r -> idCliente == null || idCliente <= 0 || (r.getIdCliente() != null && r.getIdCliente().equals(idCliente)))
                .filter(r -> desde == null || (r.getFechaCheckout() != null && !r.getFechaCheckout().isBefore(desde)))
                .filter(r -> hasta == null || (r.getFechaCheckin() != null && !r.getFechaCheckin().isAfter(hasta)))
                .filter(r -> cleanTexto.isEmpty()
                        || StringUtils.containsIgnoreCase(r.getCodigoReserva(), cleanTexto)
                        || StringUtils.containsIgnoreCase(r.getNombreCliente(), cleanTexto))
                .collect(Collectors.toList());
    }

    @Override
    public boolean existeSolapamientoHabitacion(int idHabitacion, LocalDate checkin, LocalDate checkout, Integer excludeReservaId) {
        Preconditions.checkNotNull(checkin, "Fecha check-in requerida");
        Preconditions.checkNotNull(checkout, "Fecha check-out requerida");

        String sql = "SELECT 1 FROM reservas WHERE id_habitacion = ? " +
                     "AND estado NOT IN ('CANCELADA', 'FINALIZADA') " +
                     "AND fecha_checkin < ? AND fecha_checkout > ?" +
                     (excludeReservaId != null ? " AND id_reserva <> ?" : "") +
                     " LIMIT 1";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idHabitacion);
            ps.setDate(2, Date.valueOf(checkout));
            ps.setDate(3, Date.valueOf(checkin));
            if (excludeReservaId != null) {
                ps.setInt(4, excludeReservaId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al verificar solapamiento para habitacion", e);
        }
    }

    @Override
    public int contarReservasSolapadasPorTipo(int idTipoHabitacion, LocalDate checkin, LocalDate checkout, Integer excludeReservaId) {
        Preconditions.checkNotNull(checkin, "Fecha check-in requerida");
        Preconditions.checkNotNull(checkout, "Fecha check-out requerida");

        String sql = "SELECT COUNT(*) FROM reservas WHERE id_tipo_habitacion = ? " +
                     "AND estado NOT IN ('CANCELADA', 'FINALIZADA') " +
                     "AND fecha_checkin < ? AND fecha_checkout > ?" +
                     (excludeReservaId != null ? " AND id_reserva <> ?" : "");

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTipoHabitacion);
            ps.setDate(2, Date.valueOf(checkout));
            ps.setDate(3, Date.valueOf(checkin));
            if (excludeReservaId != null) {
                ps.setInt(4, excludeReservaId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al contar solapamientos para tipo", e);
        }
        return 0;
    }

    @Override
    public List<Integer> findHabitacionesOcupadasEnRango(LocalDate checkin, LocalDate checkout) {
        Preconditions.checkNotNull(checkin, "Fecha check-in requerida");
        Preconditions.checkNotNull(checkout, "Fecha check-out requerida");

        List<Integer> ocupadas = new ArrayList<>();
        String sql = "SELECT DISTINCT id_habitacion FROM reservas " +
                     "WHERE id_habitacion IS NOT NULL " +
                     "AND estado NOT IN ('CANCELADA', 'FINALIZADA') " +
                     "AND fecha_checkin < ? AND fecha_checkout > ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(checkout));
            ps.setDate(2, Date.valueOf(checkin));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ocupadas.add(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar habitaciones ocupadas en rango", e);
        }
        return ocupadas;
    }

    @Override
    public void bloquearTipoHabitacion(int idTipoHabitacion) {
        // Dentro de una transaccion el bloqueo se mantiene hasta el commit/rollback, por lo que
        // la validacion de cupo y el INSERT/UPDATE posteriores quedan serializados por categoria.
        String sql = "SELECT id_tipo FROM tipos_habitacion WHERE id_tipo = ? FOR UPDATE";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTipoHabitacion);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al bloquear la categoria", e);
        }
    }

    @Override
    public ReservaDTO save(ReservaDTO reserva) {
        Preconditions.checkNotNull(reserva, "ReservaDTO no puede ser nulo");
        Preconditions.checkArgument(StringUtils.isNotBlank(reserva.getCodigoReserva()), "Codigo de reserva obligatorio");
        Preconditions.checkArgument(reserva.getIdCliente() != null && reserva.getIdCliente() > 0,
                "La reserva debe tener un cliente titular");

        String sql = "INSERT INTO reservas (codigo_reserva, id_cliente, id_tipo_habitacion, id_habitacion, id_paquete, " +
                     "fecha_checkin, fecha_checkout, numero_huespedes, solicita_factura, comentarios, " +
                     "precio_alojamiento, precio_servicios_extra, monto_total, estado, origen, clave_idempotencia) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection()) {
            // Bloqueo pesimista para prevenir doble asignacion concurrente dentro de la transaccion
            if (reserva.getIdHabitacion() != null && reserva.getIdHabitacion() > 0) {
                try (PreparedStatement lockPs = conn.prepareStatement("SELECT id_habitacion FROM habitaciones WHERE id_habitacion = ? FOR UPDATE")) {
                    lockPs.setInt(1, reserva.getIdHabitacion());
                    lockPs.executeQuery();
                }
                if (existeSolapamientoHabitacion(reserva.getIdHabitacion(), reserva.getFechaCheckin(), reserva.getFechaCheckout(), null)) {
                    throw new IllegalStateException("Conflicto de fechas: la habitacion seleccionada ya se encuentra reservada en ese rango.");
                }
            } else if (reserva.getIdTipoHabitacion() != null && reserva.getIdTipoHabitacion() > 0) {
                try (PreparedStatement lockPs = conn.prepareStatement("SELECT id_tipo FROM tipos_habitacion WHERE id_tipo = ? FOR UPDATE")) {
                    lockPs.setInt(1, reserva.getIdTipoHabitacion());
                    lockPs.executeQuery();
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, reserva.getCodigoReserva());
                ps.setInt(2, reserva.getIdCliente());
                ps.setInt(3, reserva.getIdTipoHabitacion());
                if (reserva.getIdHabitacion() != null && reserva.getIdHabitacion() > 0) {
                    ps.setInt(4, reserva.getIdHabitacion());
                } else {
                    ps.setNull(4, Types.INTEGER);
                }
                if (reserva.getIdPaquete() != null && reserva.getIdPaquete() > 0) {
                    ps.setInt(5, reserva.getIdPaquete());
                } else {
                    ps.setNull(5, Types.INTEGER);
                }
                ps.setDate(6, Date.valueOf(reserva.getFechaCheckin()));
                ps.setDate(7, Date.valueOf(reserva.getFechaCheckout()));
                ps.setInt(8, reserva.getNumeroHuespedes() != null ? reserva.getNumeroHuespedes() : 1);
                ps.setBoolean(9, Boolean.TRUE.equals(reserva.getSolicitaFactura()));
                ps.setString(10, StringUtils.trimToEmpty(reserva.getComentarios()));
                ps.setBigDecimal(11, reserva.getPrecioAlojamiento());
                ps.setBigDecimal(12, reserva.getPrecioServiciosExtra() != null ? reserva.getPrecioServiciosExtra() : BigDecimal.ZERO);
                ps.setBigDecimal(13, reserva.getMontoTotal());
                ps.setString(14, StringUtils.defaultIfBlank(reserva.getEstado(), "PENDIENTE"));
                ps.setString(15, StringUtils.defaultIfBlank(reserva.getOrigen(), "WEB"));
                if (StringUtils.isNotBlank(reserva.getClaveIdempotencia())) {
                    ps.setString(16, StringUtils.trimToEmpty(reserva.getClaveIdempotencia()));
                } else {
                    ps.setNull(16, Types.VARCHAR);
                }

                ps.executeUpdate();
                try (ResultSet gk = ps.getGeneratedKeys()) {
                    if (gk.next()) {
                        reserva.setIdReserva(gk.getInt(1));
                    }
                }
            }
            LOGGER.info("Reserva {} persistida en PostgreSQL con ID={}.", reserva.getCodigoReserva(), reserva.getIdReserva());
            return reserva;
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar reserva", e);
        }
    }

    @Override
    public boolean updateReserva(ReservaDTO reserva) {
        Preconditions.checkNotNull(reserva, "ReservaDTO requerido");
        Preconditions.checkArgument(reserva.getIdReserva() != null && reserva.getIdReserva() > 0, "ID de reserva invalido");

        String sql = "UPDATE reservas SET id_tipo_habitacion = ?, id_habitacion = ?, id_paquete = ?, fecha_checkin = ?, fecha_checkout = ?, " +
                     "numero_huespedes = ?, solicita_factura = ?, comentarios = ?, " +
                     "precio_alojamiento = ?, precio_servicios_extra = ?, monto_total = ? " +
                     "WHERE id_reserva = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reserva.getIdTipoHabitacion());
            if (reserva.getIdHabitacion() != null && reserva.getIdHabitacion() > 0) {
                ps.setInt(2, reserva.getIdHabitacion());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            if (reserva.getIdPaquete() != null && reserva.getIdPaquete() > 0) {
                ps.setInt(3, reserva.getIdPaquete());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setDate(4, Date.valueOf(reserva.getFechaCheckin()));
            ps.setDate(5, Date.valueOf(reserva.getFechaCheckout()));
            ps.setInt(6, reserva.getNumeroHuespedes() != null ? reserva.getNumeroHuespedes() : 1);
            ps.setBoolean(7, Boolean.TRUE.equals(reserva.getSolicitaFactura()));
            ps.setString(8, StringUtils.trimToEmpty(reserva.getComentarios()));
            ps.setBigDecimal(9, reserva.getPrecioAlojamiento());
            ps.setBigDecimal(10, reserva.getPrecioServiciosExtra() != null ? reserva.getPrecioServiciosExtra() : BigDecimal.ZERO);
            ps.setBigDecimal(11, reserva.getMontoTotal());
            ps.setInt(12, reserva.getIdReserva());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar reserva", e);
        }
    }

    @Override
    public boolean updateEstado(int idReserva, String nuevoEstado) {
        Preconditions.checkArgument(idReserva > 0, "ID de reserva invalido");
        Preconditions.checkArgument(StringUtils.isNotBlank(nuevoEstado), "El nuevo estado es obligatorio");

        String sql = "UPDATE reservas SET estado = ? WHERE id_reserva = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoEstado.trim().toUpperCase());
            ps.setInt(2, idReserva);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al actualizar estado de reserva", e);
        }
    }

    @Override
    public boolean assignHabitacion(int idReserva, int idHabitacion, String numeroHabitacion) {
        String sql = "UPDATE reservas SET id_habitacion = ? WHERE id_reserva = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idHabitacion);
            ps.setInt(2, idReserva);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al asignar habitacion a reserva", e);
        }
    }

    private boolean esReservaActiva(String estado) {
        return !"CANCELADA".equalsIgnoreCase(estado) && !"FINALIZADA".equalsIgnoreCase(estado);
    }

    private boolean seSolapan(LocalDate inicioA, LocalDate finA, LocalDate inicioB, LocalDate finB) {
        return inicioA != null && finA != null && inicioA.isBefore(finB) && finA.isAfter(inicioB);
    }

    private ReservaDTO mapRow(ResultSet rs) throws SQLException {
        ReservaDTO r = new ReservaDTO();
        r.setIdReserva(rs.getInt("id_reserva"));
        r.setCodigoReserva(rs.getString("codigo_reserva"));
        r.setIdCliente(rs.getInt("id_cliente"));
        r.setNombreCliente(rs.getString("nombre_cliente"));
        r.setIdTipoHabitacion(rs.getInt("id_tipo_habitacion"));
        r.setNombreTipoHabitacion(rs.getString("nombre_tipo"));
        int idHab = rs.getInt("id_habitacion");
        r.setIdHabitacion(rs.wasNull() ? null : idHab);
        r.setNumeroHabitacion(rs.getString("numero_habitacion"));
        int idPaq = rs.getInt("id_paquete");
        r.setIdPaquete(rs.wasNull() ? null : idPaq);
        r.setTituloPaquete(rs.getString("titulo_paquete"));

        Date ci = rs.getDate("fecha_checkin");
        if (ci != null) r.setFechaCheckin(ci.toLocalDate());
        Date co = rs.getDate("fecha_checkout");
        if (co != null) r.setFechaCheckout(co.toLocalDate());

        r.setNumeroHuespedes(rs.getInt("numero_huespedes"));
        r.setSolicitaFactura(rs.getBoolean("solicita_factura"));
        r.setComentarios(rs.getString("comentarios"));
        r.setPrecioAlojamiento(rs.getBigDecimal("precio_alojamiento"));
        r.setPrecioServiciosExtra(rs.getBigDecimal("precio_servicios_extra"));
        r.setMontoTotal(rs.getBigDecimal("monto_total"));
        r.setEstado(rs.getString("estado"));
        r.setOrigen(rs.getString("origen"));
        r.setClaveIdempotencia(rs.getString("clave_idempotencia"));
        Timestamp ts = rs.getTimestamp("fecha_creacion");
        if (ts != null) r.setFechaCreacion(ts.toLocalDateTime());
        return r;
    }
}
