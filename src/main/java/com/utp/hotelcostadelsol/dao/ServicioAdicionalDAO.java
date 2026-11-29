package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementacion PostgreSQL + fallback resiliente para Servicios Adicionales.
 */
public class ServicioAdicionalDAO implements IServicioAdicionalDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServicioAdicionalDAO.class);
    private static final List<ServicioAdicionalDTO> MOCK_SERVICIOS = ImmutableList.of(
            new ServicioAdicionalDTO(1, "restaurante", "Restaurante Gourmet",
                    "Buffet internacional y platos típicos preparados por los mejores chefs.",
                    new BigDecimal("80.00"), "servicio", "restaurant.png", true),
            new ServicioAdicionalDTO(2, "spa", "Spa & Bienestar",
                    "Masajes, sauna y tratamientos de relajación para renovar energías.",
                    new BigDecimal("150.00"), "sesión", "spa.png", true),
            new ServicioAdicionalDTO(3, "laptop", "Alquiler de laptops",
                    "Laptops con Windows 11, Office y WiFi incluido. Ideal para viajeros de negocios.",
                    new BigDecimal("45.00"), "día", "Laptop.png", true),
            new ServicioAdicionalDTO(4, "sala_juntas", "Sala de juntas",
                    "Espacio equipado con proyector, pizarra, café y agua. Capacidad hasta 12 personas.",
                    new BigDecimal("120.00"), "hora", "juntas.jpg", true),
            new ServicioAdicionalDTO(5, "lavanderia", "Lavandería & tintorería",
                    "Lavado, secado y planchado express. Devolución en menos de 12 horas.",
                    new BigDecimal("25.00"), "prenda", "lavanderia.jpg", true),
            new ServicioAdicionalDTO(6, "traslado_aeropuerto", "Traslado al aeropuerto",
                    "Transporte privado ida o vuelta al aeropuerto internacional de Chiclayo.",
                    new BigDecimal("65.00"), "viaje", "traslado.png", true)
    );

    @Override
    public List<ServicioAdicionalDTO> findAllActivos() {
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_SERVICIOS;
        }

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
            LOGGER.error("Error al listar servicios adicionales en PostgreSQL: {}", e.getMessage());
            return MOCK_SERVICIOS;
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
