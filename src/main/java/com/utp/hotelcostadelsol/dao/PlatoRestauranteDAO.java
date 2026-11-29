package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import org.apache.commons.lang3.StringUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementacion PostgreSQL para Platos del Restaurante.
 */
public class PlatoRestauranteDAO implements IPlatoRestauranteDAO {

    @Override
    public List<PlatoRestauranteDTO> findAllActivos() {
        List<PlatoRestauranteDTO> list = new ArrayList<>();
        String sql = "SELECT id_plato, codigo, categoria, titulo, descripcion, precio, precio_texto, badge, nota, imagen_url, activo " +
                     "FROM platos_restaurante WHERE activo = TRUE ORDER BY id_plato ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new PlatoRestauranteDTO(
                        rs.getInt("id_plato"),
                        rs.getString("codigo"),
                        rs.getString("categoria"),
                        rs.getString("titulo"),
                        rs.getString("descripcion"),
                        rs.getBigDecimal("precio"),
                        rs.getString("precio_texto"),
                        rs.getString("badge"),
                        rs.getString("nota"),
                        rs.getString("imagen_url"),
                        rs.getBoolean("activo")
                ));
            }
            return ImmutableList.copyOf(list);
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar platos de restaurante en PostgreSQL", e);
        }
    }

    @Override
    public List<PlatoRestauranteDTO> findByCategoria(String categoria) {
        if (StringUtils.isBlank(categoria) || "todos".equalsIgnoreCase(categoria.trim())) {
            return findAllActivos();
        }
        String clean = categoria.trim();
        return findAllActivos().stream()
                .filter(p -> StringUtils.equalsIgnoreCase(p.getCategoria(), clean))
                .collect(Collectors.toList());
    }
}
