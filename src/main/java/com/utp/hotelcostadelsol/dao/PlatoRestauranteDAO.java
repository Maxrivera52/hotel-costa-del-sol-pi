package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementacion PostgreSQL + fallback resiliente para Platos del Restaurante.
 */
public class PlatoRestauranteDAO implements IPlatoRestauranteDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlatoRestauranteDAO.class);
    private static final List<PlatoRestauranteDTO> MOCK_PLATOS = ImmutableList.of(
            new PlatoRestauranteDTO(1, "desayuno-americano", "desayuno", "Desayuno Americano",
                    "Huevos preparados al gusto (fritos, revueltos o en tortilla), tocino crocante, tostadas con mantequilla y mermelada, jugo de naranja recién exprimido y café o té a elección.",
                    new BigDecimal("38.00"), "S/. 38.00 por persona", "Desayuno",
                    "* Servido de 6:30 am a 10:00 am. Consultar opción sin gluten.", "DesayunoAmericano.jpg", true),
            new PlatoRestauranteDTO(2, "buffet-continental", "desayuno", "Buffet Continental",
                    "Estación libre de panes artesanales, frutas de temporada, yogures, cereales, embutidos, quesos y una selección de bebidas calientes y jugos naturales.",
                    new BigDecimal("55.00"), "S/. 55.00 por persona", "Desayuno",
                    "* Precio incluye acceso ilimitado a la estación de buffet.", "Inicio.jpg", true),
            new PlatoRestauranteDTO(3, "almuerzo-ejecutivo", "almuerzo", "Almuerzo Ejecutivo",
                    "Menú de tres tiempos que varía cada día: entrada del día, plato de fondo a elección entre carne, pollo o pescado, postre casero y bebida incluida.",
                    new BigDecimal("45.00"), "S/. 45.00 por persona", "Almuerzo",
                    "* Disponible de lunes a viernes de 12:00 pm a 3:00 pm.", "AlmuerzoEjecutivo.jpg", true),
            new PlatoRestauranteDTO(4, "causa-nortena", "almuerzo", "Causa a la Norteña",
                    "Causa de papa amarilla sazonada con ají amarillo, rellena de una generosa porción de mariscos frescos y coronada con salsa criolla.",
                    new BigDecimal("32.00"), "S/. 32.00 por porción", "Almuerzo",
                    "* Plato bandera de la cocina norteña, preparado el mismo día.", "piscina.jpg", true),
            new PlatoRestauranteDTO(5, "cena-carta", "cena", "Cena a la Carta",
                    "Selección premium de carnes, pescados y mariscos preparados al momento por nuestro chef, acompañados de guarniciones de temporada.",
                    new BigDecimal("65.00"), "Desde S/. 65.00 por persona", "Cena",
                    "* Precio varía según el corte o pescado elegido. Consultar carta completa en sala.", "CenaAlaCarta.jpg", true),
            new PlatoRestauranteDTO(6, "cena-romantica", "cena", "Cena Romántica",
                    "Menú especial para parejas que incluye entrada compartida, plato principal a elección, postre para compartir y una copa de vino por persona, en un ambiente íntimo con velas.",
                    new BigDecimal("180.00"), "S/. 180.00 (para 2 personas)", "Cena",
                    "* Reserva con al menos 24 horas de anticipación.", "suitepresidencial.jpg", true)
    );

    @Override
    public List<PlatoRestauranteDTO> findAllActivos() {
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_PLATOS;
        }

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
            LOGGER.error("Error al listar platos de restaurante en PostgreSQL: {}", e.getMessage());
            return MOCK_PLATOS;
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
