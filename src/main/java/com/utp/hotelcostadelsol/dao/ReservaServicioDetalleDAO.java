package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ReservaServicioDetalleDTO;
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
import java.util.stream.Collectors;

/**
 * Implementacion PostgreSQL + fallback resiliente para el detalle de servicios adicionales por reserva.
 */
public class ReservaServicioDetalleDAO implements IReservaServicioDetalleDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservaServicioDetalleDAO.class);
    private static final List<ReservaServicioDetalleDTO> MOCK_DETALLES = new ArrayList<>();

    static {
        MOCK_DETALLES.add(new ReservaServicioDetalleDTO(1, 2, 1, "Restaurante Gourmet", 1, new BigDecimal("80.00"), new BigDecimal("80.00")));
        MOCK_DETALLES.add(new ReservaServicioDetalleDTO(2, 4, 4, "Sala de juntas", 1, new BigDecimal("120.00"), new BigDecimal("120.00")));
    }

    @Override
    public List<ReservaServicioDetalleDTO> findByReserva(int idReserva) {
        if (idReserva <= 0) {
            return List.of();
        }
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_DETALLES.stream()
                    .filter(d -> d.getIdReserva() != null && d.getIdReserva() == idReserva)
                    .collect(Collectors.toList());
        }

        List<ReservaServicioDetalleDTO> list = new ArrayList<>();
        String sql = "SELECT d.id_detalle, d.id_reserva, d.id_servicio, sa.nombre AS nombre_servicio, " +
                     "d.cantidad, d.precio_unitario, d.subtotal " +
                     "FROM reserva_servicios_detalle d " +
                     "JOIN servicios_adicionales sa ON d.id_servicio = sa.id_servicio " +
                     "WHERE d.id_reserva = ? ORDER BY d.id_detalle ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ReservaServicioDetalleDTO(
                            rs.getInt("id_detalle"),
                            rs.getInt("id_reserva"),
                            rs.getInt("id_servicio"),
                            rs.getString("nombre_servicio"),
                            rs.getInt("cantidad"),
                            rs.getBigDecimal("precio_unitario"),
                            rs.getBigDecimal("subtotal")
                    ));
                }
            }
            return ImmutableList.copyOf(list);
        } catch (SQLException e) {
            LOGGER.error("Error al consultar servicios de reserva {}: {}", idReserva, e.getMessage());
            return List.of();
        }
    }

    @Override
    public ReservaServicioDetalleDTO save(ReservaServicioDetalleDTO detalle) {
        Preconditions.checkNotNull(detalle, "ReservaServicioDetalleDTO requerido");
        Preconditions.checkArgument(detalle.getIdReserva() != null && detalle.getIdReserva() > 0, "idReserva invalido");
        Preconditions.checkArgument(detalle.getIdServicio() != null && detalle.getIdServicio() > 0, "idServicio invalido");

        if (!DatabaseConfig.isDbAvailable()) {
            int nextId = MOCK_DETALLES.stream()
                    .mapToInt(d -> d.getIdDetalle() != null ? d.getIdDetalle() : 0)
                    .max().orElse(0) + 1;
            detalle.setIdDetalle(nextId);
            MOCK_DETALLES.add(detalle);
            return detalle;
        }

        String sql = "INSERT INTO reserva_servicios_detalle (id_reserva, id_servicio, cantidad, precio_unitario, subtotal) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, detalle.getIdReserva());
            ps.setInt(2, detalle.getIdServicio());
            ps.setInt(3, detalle.getCantidad() != null && detalle.getCantidad() > 0 ? detalle.getCantidad() : 1);
            ps.setBigDecimal(4, detalle.getPrecioUnitario());
            ps.setBigDecimal(5, detalle.getSubtotal());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    detalle.setIdDetalle(gk.getInt(1));
                }
            }
            return detalle;
        } catch (SQLException e) {
            LOGGER.error("Error al guardar servicio adicional de reserva {}: {}", detalle.getIdReserva(), e.getMessage());
            throw new RuntimeException("No se pudo guardar el servicio adicional de la reserva", e);
        }
    }

    @Override
    public boolean deleteByReserva(int idReserva) {
        if (idReserva <= 0) {
            return false;
        }
        if (!DatabaseConfig.isDbAvailable()) {
            return MOCK_DETALLES.removeIf(d -> d.getIdReserva() != null && d.getIdReserva() == idReserva);
        }
        String sql = "DELETE FROM reserva_servicios_detalle WHERE id_reserva = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Error al eliminar servicios de reserva {}: {}", idReserva, e.getMessage());
            return false;
        }
    }
}
