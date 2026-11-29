package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.ConsultaContactoDTO;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementacion PostgreSQL + fallback resiliente para Consultas de Contacto.
 */
public class ConsultaContactoDAO implements IConsultaContactoDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsultaContactoDAO.class);
    private static final List<ConsultaContactoDTO> MOCK_CONSULTAS = new ArrayList<>();

    static {
        MOCK_CONSULTAS.add(new ConsultaContactoDTO(
                1, "Carlos Mendoza Paredes", "cmendoza@empresa.pe", "944112233",
                4, "Suite Junior Costa del Sol", 4, "Paquete Eventos",
                LocalDate.now().plusDays(15), LocalDate.now().plusDays(17),
                12, "Solicitamos cotización corporativa para directorio en Chiclayo.",
                "PENDIENTE", LocalDateTime.now().minusHours(3)
        ));
    }

    @Override
    public ConsultaContactoDTO save(ConsultaContactoDTO consulta) {
        Preconditions.checkNotNull(consulta, "ConsultaContactoDTO requerido");

        if (!DatabaseConfig.isDbAvailable()) {
            int nextId = MOCK_CONSULTAS.stream()
                    .mapToInt(c -> c.getIdConsulta() != null ? c.getIdConsulta() : 0)
                    .max().orElse(0) + 1;
            consulta.setIdConsulta(nextId);
            if (consulta.getFechaCreacion() == null) {
                consulta.setFechaCreacion(LocalDateTime.now());
            }
            MOCK_CONSULTAS.add(0, consulta);
            return consulta;
        }

        String sql = "INSERT INTO consultas_contacto (nombre_completo, email, telefono, id_tipo_habitacion, id_paquete, " +
                     "fecha_checkin, fecha_checkout, numero_huespedes, mensaje, estado) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, StringUtils.trimToEmpty(consulta.getNombreCompleto()));
            ps.setString(2, StringUtils.trimToEmpty(consulta.getEmail()));
            ps.setString(3, StringUtils.trimToEmpty(consulta.getTelefono()));
            if (consulta.getIdTipoHabitacion() != null && consulta.getIdTipoHabitacion() > 0) {
                ps.setInt(4, consulta.getIdTipoHabitacion());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            if (consulta.getIdPaquete() != null && consulta.getIdPaquete() > 0) {
                ps.setInt(5, consulta.getIdPaquete());
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            if (consulta.getFechaCheckin() != null) {
                ps.setDate(6, Date.valueOf(consulta.getFechaCheckin()));
            } else {
                ps.setNull(6, Types.DATE);
            }
            if (consulta.getFechaCheckout() != null) {
                ps.setDate(7, Date.valueOf(consulta.getFechaCheckout()));
            } else {
                ps.setNull(7, Types.DATE);
            }
            ps.setInt(8, consulta.getNumeroHuespedes() != null && consulta.getNumeroHuespedes() > 0 ? consulta.getNumeroHuespedes() : 1);
            ps.setString(9, StringUtils.trimToEmpty(consulta.getMensaje()));
            ps.setString(10, StringUtils.defaultIfBlank(consulta.getEstado(), "PENDIENTE"));

            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    consulta.setIdConsulta(gk.getInt(1));
                }
            }
            return consulta;
        } catch (SQLException e) {
            LOGGER.error("Error al persistir consulta de contacto: {}", e.getMessage());
            throw new RuntimeException("No se pudo registrar la consulta de contacto", e);
        }
    }

    @Override
    public List<ConsultaContactoDTO> findAll() {
        if (!DatabaseConfig.isDbAvailable()) {
            return ImmutableList.copyOf(MOCK_CONSULTAS);
        }

        List<ConsultaContactoDTO> list = new ArrayList<>();
        String sql = "SELECT c.id_consulta, c.nombre_completo, c.email, c.telefono, " +
                     "c.id_tipo_habitacion, th.nombre AS nombre_tipo, " +
                     "c.id_paquete, p.titulo AS titulo_paquete, " +
                     "c.fecha_checkin, c.fecha_checkout, c.numero_huespedes, c.mensaje, c.estado, c.fecha_creacion " +
                     "FROM consultas_contacto c " +
                     "LEFT JOIN tipos_habitacion th ON c.id_tipo_habitacion = th.id_tipo " +
                     "LEFT JOIN paquetes p ON c.id_paquete = p.id_paquete " +
                     "ORDER BY c.fecha_creacion DESC, c.id_consulta DESC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int idTipo = rs.getInt("id_tipo_habitacion");
                Integer idTipoVal = rs.wasNull() ? null : idTipo;
                int idPaq = rs.getInt("id_paquete");
                Integer idPaqVal = rs.wasNull() ? null : idPaq;
                Date ci = rs.getDate("fecha_checkin");
                Date co = rs.getDate("fecha_checkout");
                Timestamp ts = rs.getTimestamp("fecha_creacion");

                list.add(new ConsultaContactoDTO(
                        rs.getInt("id_consulta"),
                        rs.getString("nombre_completo"),
                        rs.getString("email"),
                        rs.getString("telefono"),
                        idTipoVal,
                        rs.getString("nombre_tipo"),
                        idPaqVal,
                        rs.getString("titulo_paquete"),
                        ci != null ? ci.toLocalDate() : null,
                        co != null ? co.toLocalDate() : null,
                        rs.getInt("numero_huespedes"),
                        rs.getString("mensaje"),
                        rs.getString("estado"),
                        ts != null ? ts.toLocalDateTime() : LocalDateTime.now()
                ));
            }
            return ImmutableList.copyOf(list);
        } catch (SQLException e) {
            LOGGER.error("Error al listar consultas de contacto en PostgreSQL: {}", e.getMessage());
            return ImmutableList.copyOf(MOCK_CONSULTAS);
        }
    }

    @Override
    public boolean updateEstado(int idConsulta, String nuevoEstado) {
        if (idConsulta <= 0 || StringUtils.isBlank(nuevoEstado)) {
            return false;
        }
        String estadoUpper = nuevoEstado.trim().toUpperCase();
        if (!DatabaseConfig.isDbAvailable()) {
            for (ConsultaContactoDTO c : MOCK_CONSULTAS) {
                if (c.getIdConsulta() != null && c.getIdConsulta() == idConsulta) {
                    c.setEstado(estadoUpper);
                    return true;
                }
            }
            return false;
        }

        String sql = "UPDATE consultas_contacto SET estado = ? WHERE id_consulta = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, estadoUpper);
            ps.setInt(2, idConsulta);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Error al actualizar estado de consulta {}: {}", idConsulta, e.getMessage());
            return false;
        }
    }
}
