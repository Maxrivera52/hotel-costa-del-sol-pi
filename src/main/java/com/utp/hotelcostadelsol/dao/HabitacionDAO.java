package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacion DAO para la entidad Habitacion sobre PostgreSQL,
 * aplicando IHabitacionDAO, Google Guava, Apache Commons Lang3 y Logback.
 */
public class HabitacionDAO implements IHabitacionDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(HabitacionDAO.class);

    @Override
    public List<HabitacionDTO> findAll() {
        List<HabitacionDTO> list = new ArrayList<>();
        String sql = "SELECT h.id_habitacion, h.id_tipo, h.numero, h.piso, t.nombre AS tipo_nombre, " +
                     "h.estado, h.precio_por_noche, h.observaciones, h.activo " +
                     "FROM habitaciones h " +
                     "JOIN tipos_habitacion t ON h.id_tipo = t.id_tipo " +
                     "ORDER BY h.piso ASC, h.numero ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                HabitacionDTO dto = new HabitacionDTO(
                    rs.getInt("id_habitacion"),
                    rs.getInt("id_tipo"),
                    rs.getString("numero"),
                    rs.getInt("piso"),
                    rs.getString("tipo_nombre"),
                    rs.getString("estado"),
                    rs.getBigDecimal("precio_por_noche"),
                    rs.getString("observaciones")
                );
                dto.setActivo(rs.getBoolean("activo"));
                list.add(dto);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar habitaciones desde PostgreSQL", e);
        }
        return list;
    }

    @Override
    public Optional<HabitacionDTO> findById(int idHabitacion) {
        return findAll().stream()
                .filter(h -> h.getIdHabitacion() == idHabitacion)
                .findFirst();
    }

    @Override
    public List<HabitacionDTO> findByFiltro(String estado, Integer idTipo) {
        List<HabitacionDTO> todas = findAll();
        List<HabitacionDTO> filtradas = new ArrayList<>();

        for (HabitacionDTO h : todas) {
            boolean matchEstado = (StringUtils.isBlank(estado) || StringUtils.equalsIgnoreCase(h.getEstado(), estado.trim()));
            boolean matchTipo = (idTipo == null || idTipo <= 0 || h.getIdTipo() == idTipo);

            if (matchEstado && matchTipo) {
                filtradas.add(h);
            }
        }
        return filtradas;
    }

    @Override
    public boolean existsByNumero(String numero, Integer excludeIdHabitacion) {
        if (StringUtils.isBlank(numero)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(numero);
        String sql = "SELECT 1 FROM habitaciones WHERE LOWER(TRIM(numero)) = LOWER(?)"
                + (excludeIdHabitacion != null ? " AND id_habitacion <> ?" : "") + " LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clean);
            if (excludeIdHabitacion != null) {
                ps.setInt(2, excludeIdHabitacion);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL verificando numero de habitacion", e);
        }
    }

    @Override
    public boolean save(HabitacionDTO h) {
        Preconditions.checkNotNull(h, "HabitacionDTO no puede ser nulo");
        Preconditions.checkArgument(StringUtils.isNotBlank(h.getNumero()), "El numero de habitacion es obligatorio");

        String sql = "INSERT INTO habitaciones (id_tipo, numero, piso, estado, precio_por_noche, observaciones, activo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, h.getIdTipo());
            ps.setString(2, StringUtils.trimToEmpty(h.getNumero()));
            ps.setInt(3, h.getPiso());
            ps.setString(4, StringUtils.defaultIfBlank(h.getEstado(), "DISPONIBLE"));
            ps.setBigDecimal(5, h.getPrecioPorNoche());
            ps.setString(6, StringUtils.trimToEmpty(h.getObservaciones()));
            ps.setBoolean(7, h.isActivo());

            boolean ok = ps.executeUpdate() > 0;
            if (ok) {
                LOGGER.info("Habitacion {} insertada en PostgreSQL.", h.getNumero());
            }
            return ok;
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar habitacion", e);
        }
    }

    @Override
    public boolean update(HabitacionDTO h) {
        Preconditions.checkNotNull(h, "HabitacionDTO no puede ser nulo");
        Preconditions.checkArgument(h.getIdHabitacion() > 0, "ID de habitacion invalido");

        String sql = "UPDATE habitaciones SET id_tipo = ?, numero = ?, piso = ?, precio_por_noche = ?, observaciones = ? " +
                     "WHERE id_habitacion = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, h.getIdTipo());
            ps.setString(2, StringUtils.trimToEmpty(h.getNumero()));
            ps.setInt(3, h.getPiso());
            ps.setBigDecimal(4, h.getPrecioPorNoche());
            ps.setString(5, StringUtils.trimToEmpty(h.getObservaciones()));
            ps.setInt(6, h.getIdHabitacion());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar habitacion", e);
        }
    }

    @Override
    public boolean updateEstado(int idHabitacion, String nuevoEstado) {
        Preconditions.checkArgument(idHabitacion > 0, "ID de habitacion invalido");
        Preconditions.checkArgument(StringUtils.isNotBlank(nuevoEstado), "El nuevo estado no puede ser vacio");

        String sql = "UPDATE habitaciones SET estado = ? WHERE id_habitacion = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, nuevoEstado.trim().toUpperCase());
            ps.setInt(2, idHabitacion);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al actualizar estado de habitacion", e);
        }
    }

    @Override
    public boolean updateActivo(int idHabitacion, boolean activo) {
        Preconditions.checkArgument(idHabitacion > 0, "ID de habitacion invalido");

        String sql = "UPDATE habitaciones SET activo = ? WHERE id_habitacion = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setInt(2, idHabitacion);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar activo de habitacion", e);
        }
    }

    @Override
    public Map<String, Integer> contarPorEstado() {
        int disponibles = 0;
        int ocupadas = 0;
        int mantenimiento = 0;

        List<HabitacionDTO> list = findAll();
        for (HabitacionDTO h : list) {
            if (!h.isActivo()) {
                continue;
            }
            if ("DISPONIBLE".equalsIgnoreCase(h.getEstado())) disponibles++;
            else if ("OCUPADA".equalsIgnoreCase(h.getEstado())) ocupadas++;
            else if ("MANTENIMIENTO".equalsIgnoreCase(h.getEstado())) mantenimiento++;
        }

        long activas = list.stream().filter(HabitacionDTO::isActivo).count();
        return ImmutableMap.of(
                "TOTAL", (int) activas,
                "DISPONIBLE", disponibles,
                "OCUPADA", ocupadas,
                "MANTENIMIENTO", mantenimiento
        );
    }
}
