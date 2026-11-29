package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import org.apache.commons.lang3.StringUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO para registrar y consultar huespedes titulares y acompanantes asociados a estancias.
 */
public class HuespedEstanciaDAO implements IHuespedEstanciaDAO {

    @Override
    public List<HuespedEstanciaDTO> findByEstancia(int idEstancia) {
        List<HuespedEstanciaDTO> list = new ArrayList<>();
        String sql = "SELECT id_huesped_estancia, id_estancia, nombre_completo, documento_tipo, documento_numero, es_titular " +
                     "FROM huespedes_estancia WHERE id_estancia = ? ORDER BY es_titular DESC, id_huesped_estancia ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEstancia);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar huespedes de estancia", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public List<HuespedEstanciaDTO> findByReserva(int idReserva) {
        List<HuespedEstanciaDTO> list = new ArrayList<>();
        String sql = "SELECT he.id_huesped_estancia, he.id_estancia, he.nombre_completo, " +
                     "       he.documento_tipo, he.documento_numero, he.es_titular " +
                     "FROM huespedes_estancia he " +
                     "JOIN estancias e ON he.id_estancia = e.id_estancia " +
                     "WHERE e.id_reserva = ? " +
                     "ORDER BY he.es_titular DESC, he.id_huesped_estancia ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idReserva);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar huespedes de reserva", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public HuespedEstanciaDTO save(HuespedEstanciaDTO huesped) {
        Preconditions.checkNotNull(huesped, "HuespedEstanciaDTO requerido");
        Preconditions.checkArgument(huesped.getIdEstancia() != null && huesped.getIdEstancia() > 0, "ID de estancia requerido");
        Preconditions.checkArgument(StringUtils.isNotBlank(huesped.getNombreCompleto()), "Nombre del huesped obligatorio");
        Preconditions.checkArgument(StringUtils.isNotBlank(huesped.getDocumentoNumero()), "Documento del huesped obligatorio");

        String sql = "INSERT INTO huespedes_estancia (id_estancia, nombre_completo, documento_tipo, documento_numero, es_titular) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, huesped.getIdEstancia());
            ps.setString(2, StringUtils.trimToEmpty(huesped.getNombreCompleto()));
            ps.setString(3, StringUtils.defaultIfBlank(huesped.getDocumentoTipo(), "DNI"));
            ps.setString(4, StringUtils.trimToEmpty(huesped.getDocumentoNumero()));
            ps.setBoolean(5, huesped.isEsTitular());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    huesped.setIdHuespedEstancia(gk.getInt(1));
                }
            }
            return huesped;
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar huesped de estancia", e);
        }
    }

    private HuespedEstanciaDTO mapRow(ResultSet rs) throws SQLException {
        return new HuespedEstanciaDTO(
                rs.getInt("id_huesped_estancia"),
                rs.getInt("id_estancia"),
                rs.getString("nombre_completo"),
                rs.getString("documento_tipo"),
                rs.getString("documento_numero"),
                rs.getBoolean("es_titular")
        );
    }
}
