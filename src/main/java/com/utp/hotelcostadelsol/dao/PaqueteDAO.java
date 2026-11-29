package com.utp.hotelcostadelsol.dao;

import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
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
 * Implementacion PostgreSQL + fallback resiliente en memoria para Paquetes Especiales.
 */
public class PaqueteDAO implements IPaqueteDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaqueteDAO.class);
    private static final List<PaqueteDTO> MOCK_PAQUETES = ImmutableList.of(
            new PaqueteDTO(1, "matrimonial", "Paquete Matrimonial", "Romántico",
                    new BigDecimal("850.00"), "Desde S/. 850 por pareja",
                    "Escapada romántica de lujo en Suite Presidencial con cena, champagne y spa para parejas.",
                    "* Reserva con mínimo 7 días de anticipación.", "PaqueteMatrimonial.jpg", true,
                    List.of("2 noches en Suite Presidencial", "Cena romántica para 2 personas",
                            "Botella de champagne de bienvenida", "Decoración floral del cuarto",
                            "Sesión de spa (60 min por persona)", "Desayuno buffet incluido")),
            new PaqueteDTO(2, "familiar", "Paquete Familiar", "Familia",
                    new BigDecimal("620.00"), "Desde S/. 620 por familia",
                    "Estadía familiar con acceso libre a piscina, desayunos buffet y tour arqueológico guiado.",
                    "* Válido para grupos de hasta 4 personas. Cargo adicional por persona extra.", "PaqueteFamiliar.jpg", true,
                    List.of("2 noches en habitación familiar (4 personas)", "Acceso libre a piscina y áreas recreativas",
                            "Desayuno buffet incluido para todos", "Tour guiado a sitios arqueológicos",
                            "Kit de bienvenida para niños", "Check-out extendido hasta las 2:00 pm")),
            new PaqueteDTO(3, "cumpleanos", "Paquete Cumpleaños", "Celebración",
                    new BigDecimal("490.00"), "Desde S/. 490 por persona",
                    "Celebración inolvidable en Habitación Deluxe con torta personalizada y decoración temática.",
                    "* Disponible solo en la fecha de cumpleaños (se solicita DNI).", "PaqueteCumpleañero.jpg", true,
                    List.of("1 noche en habitación Deluxe", "Torta de cumpleaños personalizada",
                            "Decoración temática del cuarto", "Cóctel de bienvenida",
                            "Desayuno especial en la habitación", "Tarjeta de felicitación del hotel")),
            new PaqueteDTO(4, "eventos", "Paquete Eventos", "Corporativo",
                    new BigDecimal("1200.00"), "Desde S/. 1,200 por evento",
                    "Salón equipado para conferencias o recepciones con audio, video, coffee break y almuerzo ejecutivo.",
                    "* Precio por evento de 8 horas. Consultar tarifas por día completo.", "PaqueteEventos.jpg", true,
                    List.of("Salón de eventos para hasta 100 personas", "Equipo audiovisual (proyector, pantalla, micrófonos)",
                            "Coffee break (mañana y tarde)", "Almuerzo ejecutivo para todos los asistentes",
                            "Estacionamiento gratuito", "Coordinador de eventos asignado"))
    );

    @Override
    public List<PaqueteDTO> findAllActivos() {
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_PAQUETES;
        }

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
            LOGGER.error("Error al consultar paquetes en PostgreSQL: {}", e.getMessage());
            return MOCK_PAQUETES;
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
