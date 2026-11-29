package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO para el registro y verificacion de pagos y vouchers de reservas.
 */
public class PagoDAO implements IPagoDAO {

    @Override
    public List<PagoDTO> findAll() {
        List<PagoDTO> list = new ArrayList<>();
        String sql = "SELECT p.id_pago, p.id_reserva, r.codigo_reserva, p.monto, p.metodo_pago, " +
                     "       p.numero_operacion, p.comprobante_voucher, p.estado_pago, p.id_recepcionista, p.fecha_pago " +
                     "FROM pagos p " +
                     "JOIN reservas r ON p.id_reserva = r.id_reserva " +
                     "ORDER BY p.fecha_pago DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar pagos desde PostgreSQL", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public List<PagoDTO> findByReserva(int idReserva) {
        List<PagoDTO> list = new ArrayList<>();
        String sql = "SELECT p.id_pago, p.id_reserva, r.codigo_reserva, p.monto, p.metodo_pago, " +
                     "       p.numero_operacion, p.comprobante_voucher, p.estado_pago, p.id_recepcionista, p.fecha_pago " +
                     "FROM pagos p " +
                     "JOIN reservas r ON p.id_reserva = r.id_reserva " +
                     "WHERE p.id_reserva = ? " +
                     "ORDER BY p.fecha_pago DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar pagos de reserva", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public boolean existeNumeroOperacion(String numeroOperacion) {
        if (StringUtils.isBlank(numeroOperacion)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(numeroOperacion);
        String sql = "SELECT 1 FROM pagos WHERE LOWER(TRIM(numero_operacion)) = LOWER(?) LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clean);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al verificar duplicidad de numero de operacion", e);
        }
    }

    @Override
    public BigDecimal sumarPagosVerificados(int idReserva) {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM pagos WHERE id_reserva = ? AND estado_pago = 'VERIFICADO'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal total = rs.getBigDecimal(1);
                    return total != null ? total : BigDecimal.ZERO;
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al sumar pagos verificados de reserva", e);
        }
        return BigDecimal.ZERO;
    }

    @Override
    public PagoDTO save(PagoDTO pago) {
        Preconditions.checkNotNull(pago, "PagoDTO no puede ser nulo");
        Preconditions.checkArgument(pago.getMonto() != null && pago.getMonto().compareTo(BigDecimal.ZERO) > 0, "El monto debe ser mayor a cero");

        String sql = "INSERT INTO pagos (id_reserva, monto, metodo_pago, numero_operacion, comprobante_voucher, estado_pago, id_recepcionista, fecha_pago) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, pago.getIdReserva());
            ps.setBigDecimal(2, pago.getMonto());
            ps.setString(3, StringUtils.defaultIfBlank(pago.getMetodoPago(), "EFECTIVO_VENTANILLA"));
            ps.setString(4, StringUtils.trimToEmpty(pago.getNumeroOperacion()));
            ps.setString(5, StringUtils.trimToEmpty(pago.getComprobanteVoucher()));
            ps.setString(6, StringUtils.defaultIfBlank(pago.getEstadoPago(), "VERIFICADO"));
            ps.setInt(7, pago.getIdRecepcionista() != null ? pago.getIdRecepcionista() : 2);
            ps.setTimestamp(8, Timestamp.valueOf(pago.getFechaPago() != null ? pago.getFechaPago() : LocalDateTime.now()));
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    pago.setIdPago(gk.getInt(1));
                }
            }
            return pago;
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar pago en PostgreSQL", e);
        }
    }

    private PagoDTO mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("fecha_pago");
        return new PagoDTO(
                rs.getInt("id_pago"),
                rs.getInt("id_reserva"),
                rs.getString("codigo_reserva"),
                rs.getBigDecimal("monto"),
                rs.getString("metodo_pago"),
                rs.getString("numero_operacion"),
                rs.getString("comprobante_voucher"),
                rs.getString("estado_pago"),
                rs.getInt("id_recepcionista"),
                ts != null ? ts.toLocalDateTime() : LocalDateTime.now()
        );
    }
}
