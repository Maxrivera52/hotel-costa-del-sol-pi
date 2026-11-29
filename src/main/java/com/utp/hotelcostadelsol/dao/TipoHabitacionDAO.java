package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.apache.commons.lang3.StringUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * DAO para el catalogo de categorias de habitacion (TipoHabitacionDTO).
 */
public class TipoHabitacionDAO implements ITipoHabitacionDAO {

    @Override
    public List<TipoHabitacionDTO> findAll() {
        return findAllIncludingInactive().stream()
                .filter(TipoHabitacionDTO::isActivo)
                .collect(Collectors.toList());
    }

    @Override
    public List<TipoHabitacionDTO> findAllIncludingInactive() {
        List<TipoHabitacionDTO> list = new ArrayList<>();
        String sql = "SELECT id_tipo, codigo, nombre, descripcion, precio_base_noche, capacidad_maxima, imagen_url, activo " +
                     "FROM tipos_habitacion ORDER BY id_tipo";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                TipoHabitacionDTO t = new TipoHabitacionDTO(
                        rs.getInt("id_tipo"),
                        rs.getString("codigo"),
                        rs.getString("nombre"),
                        rs.getString("descripcion"),
                        rs.getBigDecimal("precio_base_noche"),
                        rs.getInt("capacidad_maxima")
                );
                t.setImagenUrl(rs.getString("imagen_url"));
                t.setActivo(rs.getBoolean("activo"));
                list.add(t);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar tipos de habitacion en PostgreSQL", e);
        }
        return list;
    }

    @Override
    public Optional<TipoHabitacionDTO> findById(int idTipo) {
        return findAllIncludingInactive().stream()
                .filter(t -> t.getIdTipo() == idTipo)
                .findFirst();
    }

    @Override
    public boolean existsByCodigo(String codigo, Integer excludeIdTipo) {
        if (StringUtils.isBlank(codigo)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(codigo);
        String sql = "SELECT 1 FROM tipos_habitacion WHERE LOWER(TRIM(codigo)) = LOWER(?)"
                + (excludeIdTipo != null ? " AND id_tipo <> ?" : "") + " LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clean);
            if (excludeIdTipo != null) {
                ps.setInt(2, excludeIdTipo);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL verificando codigo de tipo", e);
        }
    }

    @Override
    public TipoHabitacionDTO save(TipoHabitacionDTO tipo) {
        Preconditions.checkNotNull(tipo, "TipoHabitacionDTO requerido");

        String sql = "INSERT INTO tipos_habitacion (codigo, nombre, descripcion, precio_base_noche, capacidad_maxima, imagen_url, activo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, StringUtils.trimToEmpty(tipo.getCodigo()));
            ps.setString(2, StringUtils.trimToEmpty(tipo.getNombre()));
            ps.setString(3, StringUtils.trimToEmpty(tipo.getDescripcion()));
            ps.setBigDecimal(4, tipo.getPrecioBaseNoche());
            ps.setInt(5, tipo.getCapacidadMaxima());
            ps.setString(6, StringUtils.defaultIfBlank(tipo.getImagenUrl(), "habitaciondeluxe.jpg"));
            ps.setBoolean(7, tipo.isActivo());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    tipo.setIdTipo(gk.getInt(1));
                }
            }
            return tipo;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al guardar tipo habitacion", e);
        }
    }

    @Override
    public boolean update(TipoHabitacionDTO tipo) {
        Preconditions.checkNotNull(tipo, "TipoHabitacionDTO requerido");
        Preconditions.checkArgument(tipo.getIdTipo() > 0, "ID de tipo invalido");

        String sql = "UPDATE tipos_habitacion SET codigo = ?, nombre = ?, descripcion = ?, " +
                     "precio_base_noche = ?, capacidad_maxima = ?, imagen_url = ?, activo = ? WHERE id_tipo = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, StringUtils.trimToEmpty(tipo.getCodigo()));
            ps.setString(2, StringUtils.trimToEmpty(tipo.getNombre()));
            ps.setString(3, StringUtils.trimToEmpty(tipo.getDescripcion()));
            ps.setBigDecimal(4, tipo.getPrecioBaseNoche());
            ps.setInt(5, tipo.getCapacidadMaxima());
            ps.setString(6, StringUtils.defaultIfBlank(tipo.getImagenUrl(), "habitaciondeluxe.jpg"));
            ps.setBoolean(7, tipo.isActivo());
            ps.setInt(8, tipo.getIdTipo());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar tipo habitacion", e);
        }
    }
}
