package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import org.apache.commons.lang3.StringUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacion PostgreSQL para Paquetes Especiales.
 */
public class PaqueteDAO implements IPaqueteDAO {

    @Override
    public List<PaqueteDTO> findAllActivos() {
        Map<Integer, PaqueteDTO> map = new LinkedHashMap<>();
        String sqlPaquetes = "SELECT id_paquete, codigo, titulo, badge, precio, precio_texto, descripcion, nota, imagen_url, activo " +
                             "FROM paquetes WHERE activo = TRUE ORDER BY id_paquete ASC";
        String sqlDetalles = "SELECT id_paquete, item FROM paquete_detalles ORDER BY id_paquete ASC, orden ASC, id_detalle ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlPaquetes);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                PaqueteDTO dto = new PaqueteDTO(
                        rs.getInt("id_paquete"),
                        rs.getString("codigo"),
                        rs.getString("titulo"),
                        rs.getString("badge"),
                        rs.getBigDecimal("precio"),
                        rs.getString("precio_texto"),
                        rs.getString("descripcion"),
                        rs.getString("nota"),
                        rs.getString("imagen_url"),
                        rs.getBoolean("activo"),
                        new ArrayList<>()
                );
                map.put(dto.getIdPaquete(), dto);
            }

            if (!map.isEmpty()) {
                try (PreparedStatement psDet = conn.prepareStatement(sqlDetalles);
                     ResultSet rsDet = psDet.executeQuery()) {
                    while (rsDet.next()) {
                        PaqueteDTO paq = map.get(rsDet.getInt("id_paquete"));
                        if (paq != null) {
                            paq.getDetalles().add(rsDet.getString("item"));
                        }
                    }
                }
            }
            return ImmutableList.copyOf(map.values());
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar paquetes en PostgreSQL", e);
        }
    }

    @Override
    public Optional<PaqueteDTO> findById(int idPaquete) {
        if (idPaquete <= 0) {
            return Optional.empty();
        }
        return findAllActivos().stream()
                .filter(p -> p.getIdPaquete() != null && p.getIdPaquete() == idPaquete)
                .findFirst();
    }

    @Override
    public Optional<PaqueteDTO> findByCodigo(String codigo) {
        if (StringUtils.isBlank(codigo)) {
            return Optional.empty();
        }
        String clean = codigo.trim();
        return findAllActivos().stream()
                .filter(p -> StringUtils.equalsIgnoreCase(p.getCodigo(), clean))
                .findFirst();
    }
}
