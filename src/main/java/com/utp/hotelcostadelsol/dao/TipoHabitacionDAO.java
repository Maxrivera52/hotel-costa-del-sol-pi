package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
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

    private static final Logger LOGGER = LoggerFactory.getLogger(TipoHabitacionDAO.class);
    private static final List<TipoHabitacionDTO> MOCK_TIPOS = new ArrayList<>();

    static {
        MOCK_TIPOS.add(createMock(1, "simple", "Habitacion Simple Confort", "Ideal para viajes ejecutivos", "120.00", 1, "habitacionstandar.png"));
        MOCK_TIPOS.add(createMock(2, "matrimonial", "Habitacion Matrimonial Deluxe", "Cama King Size y balcon", "180.00", 2, "habitaciondeluxe.jpg"));
        MOCK_TIPOS.add(createMock(3, "doble", "Habitacion Doble Twin", "Dos camas Twin confortables", "220.00", 3, "habitaciondeluxe.jpg"));
        MOCK_TIPOS.add(createMock(4, "suite_jr", "Suite Junior Costa del Sol", "Sala de estar e hidromasaje", "320.00", 2, "suitejunior.jpg"));
        MOCK_TIPOS.add(createMock(5, "suite_pres", "Suite Presidencial Real", "Terraza panoramica y acabados VIP", "550.00", 4, "suitepresidencial.jpg"));
    }

    private static TipoHabitacionDTO createMock(int id, String codigo, String nombre, String desc,
                                                String precio, int cap, String img) {
        TipoHabitacionDTO t = new TipoHabitacionDTO(id, codigo, nombre, desc, new BigDecimal(precio), cap);
        t.setImagenUrl(img);
        t.setActivo(true);
        return t;
    }

    @Override
    public List<TipoHabitacionDTO> findAll() {
        return findAllIncludingInactive().stream()
                .filter(TipoHabitacionDTO::isActivo)
                .collect(Collectors.toList());
    }

    @Override
    public List<TipoHabitacionDTO> findAllIncludingInactive() {
        if (!DatabaseConfig.isDbAvailable()) {
            return new ArrayList<>(MOCK_TIPOS);
        }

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
            LOGGER.error("Error al consultar tipos de habitacion en PostgreSQL: {}", e.getMessage());
            return new ArrayList<>(MOCK_TIPOS);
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
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_TIPOS.stream().anyMatch(t ->
                    (excludeIdTipo == null || t.getIdTipo() != excludeIdTipo)
                    && StringUtils.equalsIgnoreCase(t.getCodigo(), clean));
        }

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
            LOGGER.error("Error SQL verificando codigo de tipo {}: {}", clean, e.getMessage());
            return false;
        }
    }

    @Override
    public TipoHabitacionDTO save(TipoHabitacionDTO tipo) {
        Preconditions.checkNotNull(tipo, "TipoHabitacionDTO requerido");

        if (!DatabaseConfig.isDbAvailable()) {
            int nextId = MOCK_TIPOS.stream().mapToInt(TipoHabitacionDTO::getIdTipo).max().orElse(0) + 1;
            tipo.setIdTipo(nextId);
            MOCK_TIPOS.add(tipo);
            return tipo;
        }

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
            LOGGER.error("Error SQL al guardar tipo habitacion {}: {}", tipo.getCodigo(), e.getMessage());
            throw new RuntimeException("No se pudo guardar la categoria de habitacion.", e);
        }
    }

    @Override
    public boolean update(TipoHabitacionDTO tipo) {
        Preconditions.checkNotNull(tipo, "TipoHabitacionDTO requerido");
        Preconditions.checkArgument(tipo.getIdTipo() > 0, "ID de tipo invalido");

        if (!DatabaseConfig.isDbAvailable()) {
            for (TipoHabitacionDTO t : MOCK_TIPOS) {
                if (t.getIdTipo() == tipo.getIdTipo()) {
                    t.setCodigo(StringUtils.trimToEmpty(tipo.getCodigo()));
                    t.setNombre(StringUtils.trimToEmpty(tipo.getNombre()));
                    t.setDescripcion(StringUtils.trimToEmpty(tipo.getDescripcion()));
                    t.setPrecioBaseNoche(tipo.getPrecioBaseNoche());
                    t.setCapacidadMaxima(tipo.getCapacidadMaxima());
                    t.setImagenUrl(StringUtils.defaultIfBlank(tipo.getImagenUrl(), t.getImagenUrl()));
                    t.setActivo(tipo.isActivo());
                    return true;
                }
            }
            return false;
        }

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
            LOGGER.error("Error SQL al actualizar tipo habitacion ID={}: {}", tipo.getIdTipo(), e.getMessage());
            return false;
        }
    }
}
