package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementacion PostgreSQL para Servicios Adicionales.
 */
public class ServicioAdicionalDAO implements IServicioAdicionalDAO {

    @Override
    public List<ServicioAdicionalDTO> findAllActivos() {
        List<ServicioAdicionalDTO> list = new ArrayList<>();
        String sql = "SELECT id_servicio, codigo, nombre, descripcion, precio, unidad, imagen_url, activo " +
                     "FROM servicios_adicionales WHERE activo = TRUE ORDER BY id_servicio ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new ServicioAdicionalDTO(
                        rs.getInt("id_servicio"),
                        rs.getString("codigo"),
                        rs.getString("nombre"),
                        rs.getString("descripcion"),
                        rs.getBigDecimal("precio"),
                        rs.getString("unidad"),
                        rs.getString("imagen_url"),
                        rs.getBoolean("activo")
                ));
            }
            return ImmutableList.copyOf(list);
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar servicios adicionales en PostgreSQL", e);
        }
    }

    @Override
    public Optional<ServicioAdicionalDTO> findById(int idServicio) {
        if (idServicio <= 0) {
            return Optional.empty();
        }
        return findAllActivos().stream()
                .filter(s -> s.getIdServicio() != null && s.getIdServicio() == idServicio)
                .findFirst();
    }
}
