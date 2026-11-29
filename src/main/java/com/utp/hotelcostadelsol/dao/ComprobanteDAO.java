package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import org.apache.commons.lang3.StringUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO PostgreSQL de los comprobantes de pago emitidos (tabla comprobantes).
 */
public class ComprobanteDAO implements IComprobanteDAO {

    private static final String SELECT_COMPROBANTE =
            "SELECT c.id_comprobante, c.id_pago, c.id_reserva, r.codigo_reserva, r.id_cliente, " +
            "       c.tipo, c.serie, c.numero, c.receptor_nombre, c.receptor_documento_tipo, " +
            "       c.receptor_documento_numero, c.receptor_direccion, c.descripcion, " +
            "       c.valor_venta, c.igv, c.total, p.metodo_pago, p.numero_operacion, " +
            "       c.id_usuario_emisor, c.fecha_emision " +
            "FROM comprobantes c " +
            "JOIN reservas r ON c.id_reserva = r.id_reserva " +
            "JOIN pagos p ON c.id_pago = p.id_pago ";

    private static final String ORDEN_RECIENTES = "ORDER BY c.fecha_emision DESC, c.id_comprobante DESC";

    @Override
    public ComprobanteDTO save(ComprobanteDTO comprobante) {
        Preconditions.checkNotNull(comprobante, "ComprobanteDTO requerido");
        Preconditions.checkArgument(comprobante.getIdPago() != null && comprobante.getIdPago() > 0,
                "El comprobante debe corresponder a un pago registrado");
        Preconditions.checkArgument(comprobante.getIdReserva() != null && comprobante.getIdReserva() > 0,
                "El comprobante debe corresponder a una reserva");
        Preconditions.checkArgument(StringUtils.isNotBlank(comprobante.getSerie()), "Serie del comprobante requerida");

        // El correlativo se calcula dentro de la misma sentencia de insercion; el bloqueo consultivo
        // por serie evita que dos cobros simultaneos obtengan el mismo numero.
        String sqlBloqueo = "SELECT pg_advisory_xact_lock(hashtext(?))";
        String sqlInsert =
                "INSERT INTO comprobantes (id_pago, id_reserva, tipo, serie, numero, receptor_nombre, " +
                "receptor_documento_tipo, receptor_documento_numero, receptor_direccion, descripcion, " +
                "valor_venta, igv, total, id_usuario_emisor) " +
                "SELECT ?, ?, ?, ?, COALESCE(MAX(numero), 0) + 1, ?, ?, ?, ?, ?, ?, ?, ?, ? " +
                "FROM comprobantes WHERE serie = ? " +
                "RETURNING id_comprobante, numero, fecha_emision";

        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement lock = conn.prepareStatement(sqlBloqueo)) {
                lock.setString(1, "comprobantes:" + comprobante.getSerie());
                lock.execute();
            }
            try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
                ps.setInt(1, comprobante.getIdPago());
                ps.setInt(2, comprobante.getIdReserva());
                ps.setString(3, comprobante.getTipo());
                ps.setString(4, comprobante.getSerie());
                ps.setString(5, StringUtils.trimToEmpty(comprobante.getReceptorNombre()));
                ps.setString(6, StringUtils.trimToEmpty(comprobante.getReceptorDocumentoTipo()));
                ps.setString(7, StringUtils.trimToEmpty(comprobante.getReceptorDocumentoNumero()));
                if (StringUtils.isNotBlank(comprobante.getReceptorDireccion())) {
                    ps.setString(8, comprobante.getReceptorDireccion().trim());
                } else {
                    ps.setNull(8, Types.VARCHAR);
                }
                ps.setString(9, StringUtils.trimToEmpty(comprobante.getDescripcion()));
                ps.setBigDecimal(10, comprobante.getValorVenta());
                ps.setBigDecimal(11, comprobante.getIgv());
                ps.setBigDecimal(12, comprobante.getTotal());
                if (comprobante.getIdUsuarioEmisor() != null && comprobante.getIdUsuarioEmisor() > 0) {
                    ps.setInt(13, comprobante.getIdUsuarioEmisor());
                } else {
                    ps.setNull(13, Types.INTEGER);
                }
                ps.setString(14, comprobante.getSerie());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("La insercion del comprobante no devolvio su numero correlativo");
                    }
                    comprobante.setIdComprobante(rs.getInt("id_comprobante"));
                    comprobante.setNumero(rs.getInt("numero"));
                    Timestamp emision = rs.getTimestamp("fecha_emision");
                    comprobante.setFechaEmision(emision != null ? emision.toLocalDateTime() : null);
                }
            }
            return comprobante;
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar el comprobante de pago", e);
        }
    }

    @Override
    public Optional<ComprobanteDTO> findById(int idComprobante) {
        String sql = SELECT_COMPROBANTE + "WHERE c.id_comprobante = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idComprobante);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar el comprobante de pago", e);
        }
    }

    @Override
    public List<ComprobanteDTO> findAll() {
        String sql = SELECT_COMPROBANTE + ORDEN_RECIENTES;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return leer(rs);
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar los comprobantes de pago", e);
        }
    }

    @Override
    public List<ComprobanteDTO> findByCliente(int idCliente) {
        String sql = SELECT_COMPROBANTE + "WHERE r.id_cliente = ? " + ORDEN_RECIENTES;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idCliente);
            try (ResultSet rs = ps.executeQuery()) {
                return leer(rs);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar los comprobantes del cliente", e);
        }
    }

    private List<ComprobanteDTO> leer(ResultSet rs) throws SQLException {
        List<ComprobanteDTO> list = new ArrayList<>();
        while (rs.next()) {
            list.add(mapRow(rs));
        }
        return ImmutableList.copyOf(list);
    }

    private ComprobanteDTO mapRow(ResultSet rs) throws SQLException {
        ComprobanteDTO c = new ComprobanteDTO();
        c.setIdComprobante(rs.getInt("id_comprobante"));
        c.setIdPago(rs.getInt("id_pago"));
        c.setIdReserva(rs.getInt("id_reserva"));
        c.setCodigoReserva(rs.getString("codigo_reserva"));
        c.setIdCliente(rs.getInt("id_cliente"));
        c.setTipo(rs.getString("tipo"));
        c.setSerie(rs.getString("serie"));
        c.setNumero(rs.getInt("numero"));
        c.setReceptorNombre(rs.getString("receptor_nombre"));
        c.setReceptorDocumentoTipo(rs.getString("receptor_documento_tipo"));
        c.setReceptorDocumentoNumero(rs.getString("receptor_documento_numero"));
        c.setReceptorDireccion(rs.getString("receptor_direccion"));
        c.setDescripcion(rs.getString("descripcion"));
        c.setValorVenta(rs.getBigDecimal("valor_venta"));
        c.setIgv(rs.getBigDecimal("igv"));
        c.setTotal(rs.getBigDecimal("total"));
        c.setMetodoPago(rs.getString("metodo_pago"));
        c.setNumeroOperacion(rs.getString("numero_operacion"));
        c.setIdUsuarioEmisor(rs.getInt("id_usuario_emisor"));
        Timestamp emision = rs.getTimestamp("fecha_emision");
        c.setFechaEmision(emision != null ? emision.toLocalDateTime() : null);
        return c;
    }
}
