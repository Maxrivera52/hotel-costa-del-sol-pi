package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementacion DAO para bloqueos programados de habitaciones por fechas sobre PostgreSQL.
 */
public class BloqueoHabitacionDAO implements IBloqueoHabitacionDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(BloqueoHabitacionDAO.class);
    private static final List<BloqueoHabitacionDTO> MOCK_BLOQUEOS = new ArrayList<>();

    static {
        MOCK_BLOQUEOS.add(new BloqueoHabitacionDTO(
                1, 4, "202", LocalDate.now().plusDays(10), LocalDate.now().plusDays(12),
                "Mantenimiento preventivo programado de aire acondicionado", true, 1, LocalDateTime.now()
        ));
    }

    @Override
    public List<BloqueoHabitacionDTO> findAll() {
        if (!DatabaseConfig.isDbAvailable()) {
            return ImmutableList.copyOf(MOCK_BLOQUEOS);
        }

        List<BloqueoHabitacionDTO> list = new ArrayList<>();
        String sql = "SELECT b.id_bloqueo, b.id_habitacion, h.numero AS numero_habitacion, " +
                     "       b.fecha_inicio, b.fecha_fin, b.motivo, b.activo, b.id_usuario_registro, b.fecha_registro " +
                     "FROM bloqueos_habitacion b " +
                     "JOIN habitaciones h ON b.id_habitacion = h.id_habitacion " +
                     "ORDER BY b.fecha_inicio DESC, b.id_bloqueo DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.error("Error al listar bloqueos de habitacion: {}", e.getMessage());
            return ImmutableList.copyOf(MOCK_BLOQUEOS);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public List<BloqueoHabitacionDTO> findActivos() {
        return findAll().stream()
                .filter(BloqueoHabitacionDTO::isActivo)
                .collect(Collectors.toList());
    }

    @Override
    public boolean existeBloqueoEnRango(int idHabitacion, LocalDate checkin, LocalDate checkout) {
        Preconditions.checkNotNull(checkin, "Fecha check-in requerida");
        Preconditions.checkNotNull(checkout, "Fecha check-out requerida");

        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_BLOQUEOS.stream().anyMatch(b ->
                    b.isActivo()
                    && b.getIdHabitacion() != null && b.getIdHabitacion() == idHabitacion
                    && b.getFechaInicio() != null && b.getFechaFin() != null
                    && b.getFechaInicio().isBefore(checkout)
                    && b.getFechaFin().isAfter(checkin));
        }

        String sql = "SELECT 1 FROM bloqueos_habitacion " +
                     "WHERE id_habitacion = ? AND activo = TRUE AND fecha_inicio < ? AND fecha_fin > ? LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idHabitacion);
            ps.setDate(2, Date.valueOf(checkout));
            ps.setDate(3, Date.valueOf(checkin));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.error("Error al consultar bloqueo en rango para habitacion {}: {}", idHabitacion, e.getMessage());
            return false;
        }
    }

    @Override
    public List<Integer> findHabitacionesBloqueadasEnRango(LocalDate checkin, LocalDate checkout) {
        Preconditions.checkNotNull(checkin, "Fecha check-in requerida");
        Preconditions.checkNotNull(checkout, "Fecha check-out requerida");

        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_BLOQUEOS.stream()
                    .filter(b -> b.isActivo() && b.getIdHabitacion() != null
                            && b.getFechaInicio() != null && b.getFechaFin() != null
                            && b.getFechaInicio().isBefore(checkout) && b.getFechaFin().isAfter(checkin))
                    .map(BloqueoHabitacionDTO::getIdHabitacion)
                    .distinct()
                    .collect(Collectors.toList());
        }

        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT DISTINCT id_habitacion FROM bloqueos_habitacion " +
                     "WHERE activo = TRUE AND fecha_inicio < ? AND fecha_fin > ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(checkout));
            ps.setDate(2, Date.valueOf(checkin));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Error al consultar habitaciones bloqueadas en rango: {}", e.getMessage());
        }
        return ids;
    }

    @Override
    public BloqueoHabitacionDTO save(BloqueoHabitacionDTO bloqueo) {
        Preconditions.checkNotNull(bloqueo, "BloqueoHabitacionDTO requerido");
        Preconditions.checkArgument(bloqueo.getIdHabitacion() != null && bloqueo.getIdHabitacion() > 0, "Habitacion requerida");
        Preconditions.checkNotNull(bloqueo.getFechaInicio(), "Fecha inicio requerida");
        Preconditions.checkNotNull(bloqueo.getFechaFin(), "Fecha fin requerida");

        if (!DatabaseConfig.isDbAvailable()) {
            int nextId = MOCK_BLOQUEOS.stream()
                    .mapToInt(b -> b.getIdBloqueo() != null ? b.getIdBloqueo() : 0)
                    .max().orElse(0) + 1;
            bloqueo.setIdBloqueo(nextId);
            bloqueo.setActivo(true);
            MOCK_BLOQUEOS.add(0, bloqueo);
            return bloqueo;
        }

        String sql = "INSERT INTO bloqueos_habitacion (id_habitacion, fecha_inicio, fecha_fin, motivo, activo, id_usuario_registro) " +
                     "VALUES (?, ?, ?, ?, TRUE, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, bloqueo.getIdHabitacion());
            ps.setDate(2, Date.valueOf(bloqueo.getFechaInicio()));
            ps.setDate(3, Date.valueOf(bloqueo.getFechaFin()));
            ps.setString(4, StringUtils.trimToEmpty(bloqueo.getMotivo()));
            if (bloqueo.getIdUsuarioRegistro() != null && bloqueo.getIdUsuarioRegistro() > 0) {
                ps.setInt(5, bloqueo.getIdUsuarioRegistro());
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    bloqueo.setIdBloqueo(gk.getInt(1));
                }
            }
            bloqueo.setActivo(true);
            return bloqueo;
        } catch (SQLException e) {
            LOGGER.error("Error SQL al guardar bloqueo: {}", e.getMessage());
            throw new RuntimeException("No se pudo guardar el bloqueo de habitacion.", e);
        }
    }

    @Override
    public boolean desactivar(int idBloqueo) {
        Preconditions.checkArgument(idBloqueo > 0, "ID de bloqueo invalido");

        if (!DatabaseConfig.isDbAvailable()) {
            for (BloqueoHabitacionDTO b : MOCK_BLOQUEOS) {
                if (b.getIdBloqueo() != null && b.getIdBloqueo() == idBloqueo) {
                    b.setActivo(false);
                    return true;
                }
            }
            return false;
        }

        String sql = "UPDATE bloqueos_habitacion SET activo = FALSE WHERE id_bloqueo = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idBloqueo);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Error SQL al desactivar bloqueo ID={}: {}", idBloqueo, e.getMessage());
            return false;
        }
    }

    private BloqueoHabitacionDTO mapRow(ResultSet rs) throws SQLException {
        Date fi = rs.getDate("fecha_inicio");
        Date ff = rs.getDate("fecha_fin");
        Timestamp fr = rs.getTimestamp("fecha_registro");
        int userId = rs.getInt("id_usuario_registro");
        return new BloqueoHabitacionDTO(
                rs.getInt("id_bloqueo"),
                rs.getInt("id_habitacion"),
                rs.getString("numero_habitacion"),
                fi != null ? fi.toLocalDate() : null,
                ff != null ? ff.toLocalDate() : null,
                rs.getString("motivo"),
                rs.getBoolean("activo"),
                rs.wasNull() ? null : userId,
                fr != null ? fr.toLocalDateTime() : LocalDateTime.now()
        );
    }
}
