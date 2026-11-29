package com.utp.hotelcostadelsol.dao;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.PasswordEncoder;
import com.utp.hotelcostadelsol.security.Rol;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * DAO para autenticacion, registro de clientes y actualizacion de perfil con BCrypt.
 */
public class UsuarioDAO implements IUsuarioDAO {

    private static final Logger LOGGER = LoggerFactory.getLogger(UsuarioDAO.class);

    @Override
    public Optional<UsuarioDTO> validarCredenciales(String identificador, String plainPassword) {
        if (StringUtils.isAnyBlank(identificador, plainPassword)) {
            return Optional.empty();
        }
        String cleanId = StringUtils.trimToEmpty(identificador);

        String sql = "SELECT u.id_usuario, u.id_rol, r.codigo AS rol_codigo, r.nombre AS rol_nombre, " +
                     "u.username, u.password_hash, u.nombre_completo, u.email, u.telefono, " +
                     "u.documento_tipo, u.documento_numero, u.estado " +
                     "FROM usuarios u " +
                     "JOIN roles r ON u.id_rol = r.id_rol " +
                     "WHERE (LOWER(u.username) = LOWER(?) OR LOWER(u.email) = LOWER(?)) AND u.estado = 'ACTIVO'";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, cleanId);
            ps.setString(2, cleanId);
            try (ResultSet rs = ps.executeQuery()) {
                // Se revisan todas las cuentas que coinciden con el identificador: si el usuario de una
                // cuenta coincide con el correo de otra, ninguna puede impedir el acceso de la otra.
                while (rs.next()) {
                    String hash = rs.getString("password_hash");
                    if (PasswordEncoder.verifyPassword(plainPassword, hash)) {
                        UsuarioDTO u = mapRow(rs);
                        LOGGER.info("Usuario autenticado contra PostgreSQL: {} ({})", u.getUsername(), u.getRolCodigo());
                        return Optional.of(u);
                    }
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al validar credenciales", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<UsuarioDTO> findById(int idUsuario) {
        if (idUsuario <= 0) {
            return Optional.empty();
        }
        String sql = "SELECT u.id_usuario, u.id_rol, r.codigo AS rol_codigo, r.nombre AS rol_nombre, " +
                     "u.username, u.password_hash, u.nombre_completo, u.email, u.telefono, " +
                     "u.documento_tipo, u.documento_numero, u.estado " +
                     "FROM usuarios u " +
                     "JOIN roles r ON u.id_rol = r.id_rol " +
                     "WHERE u.id_usuario = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al buscar usuario", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Integer> findIdByIdentificador(String identificador) {
        if (StringUtils.isBlank(identificador)) {
            return Optional.empty();
        }
        String cleanId = StringUtils.trimToEmpty(identificador);

        String sql = "SELECT id_usuario FROM usuarios " +
                     "WHERE LOWER(email) = LOWER(?) OR LOWER(username) = LOWER(?) " +
                     "ORDER BY CASE WHEN LOWER(email) = LOWER(?) THEN 0 ELSE 1 END, id_usuario LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cleanId);
            ps.setString(2, cleanId);
            ps.setString(3, cleanId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al resolver la cuenta del identificador", e);
        }
        return Optional.empty();
    }

    @Override
    public List<UsuarioDTO> findAll() {
        List<UsuarioDTO> list = new ArrayList<>();
        String sql = "SELECT u.id_usuario, u.id_rol, r.codigo AS rol_codigo, r.nombre AS rol_nombre, " +
                     "u.username, u.password_hash, u.nombre_completo, u.email, u.telefono, " +
                     "u.documento_tipo, u.documento_numero, u.estado " +
                     "FROM usuarios u " +
                     "JOIN roles r ON u.id_rol = r.id_rol " +
                     "ORDER BY u.id_usuario ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al listar usuarios", e);
        }
        return ImmutableList.copyOf(list);
    }

    @Override
    public List<UsuarioDTO> findByFiltro(String query, Integer idRol, String estado) {
        String cleanQuery = StringUtils.trimToEmpty(query).toLowerCase();
        String cleanEstado = StringUtils.trimToEmpty(estado);

        return findAll().stream()
                .filter(u -> {
                    boolean matchQuery = cleanQuery.isEmpty()
                            || StringUtils.containsIgnoreCase(u.getNombreCompleto(), cleanQuery)
                            || StringUtils.containsIgnoreCase(u.getEmail(), cleanQuery)
                            || StringUtils.containsIgnoreCase(u.getUsername(), cleanQuery)
                            || StringUtils.containsIgnoreCase(u.getDocumentoNumero(), cleanQuery);
                    boolean matchRol = (idRol == null || idRol <= 0 || u.getIdRol() == idRol);
                    boolean matchEstado = (cleanEstado.isEmpty() || StringUtils.equalsIgnoreCase(u.getEstado(), cleanEstado));
                    return matchQuery && matchRol && matchEstado;
                })
                .collect(Collectors.toList());
    }

    @Override
    public boolean existsByEmail(String email, Integer excludeUserId) {
        if (StringUtils.isBlank(email)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(email);
        return existsField("email", clean, excludeUserId);
    }

    @Override
    public boolean existsByUsername(String username, Integer excludeUserId) {
        if (StringUtils.isBlank(username)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(username);
        return existsField("username", clean, excludeUserId);
    }

    @Override
    public boolean existsByDocumento(String documentoNumero, Integer excludeUserId) {
        if (StringUtils.isBlank(documentoNumero)) {
            return false;
        }
        String clean = StringUtils.trimToEmpty(documentoNumero);
        return existsField("documento_numero", clean, excludeUserId);
    }

    private boolean existsField(String column, String value, Integer excludeUserId) {
        String sql = "SELECT 1 FROM usuarios WHERE LOWER(" + column + ") = LOWER(?)"
                + (excludeUserId != null ? " AND id_usuario <> ?" : "") + " LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value);
            if (excludeUserId != null) {
                ps.setInt(2, excludeUserId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL verificando unicidad de usuario", e);
        }
    }

    @Override
    public UsuarioDTO registrarCliente(UsuarioDTO usuario, String passwordHash) {
        usuario.setIdRol(Rol.ROLE_CLIENTE.getIdRol());
        usuario.setRolCodigo(Rol.ROLE_CLIENTE.getCodigo());
        usuario.setRolNombre(Rol.ROLE_CLIENTE.getNombre());
        return crearUsuarioConRol(usuario, passwordHash);
    }

    @Override
    public UsuarioDTO crearUsuarioConRol(UsuarioDTO usuario, String passwordHash) {
        Preconditions.checkNotNull(usuario, "UsuarioDTO requerido");
        Preconditions.checkArgument(StringUtils.isNotBlank(passwordHash), "Hash de contrasena requerido");
        Preconditions.checkArgument(usuario.getIdRol() > 0, "Rol de usuario requerido");

        usuario.setEstado(StringUtils.defaultIfBlank(usuario.getEstado(), "ACTIVO").toUpperCase());

        String sql = "INSERT INTO usuarios (id_rol, username, password_hash, nombre_completo, email, telefono, documento_tipo, documento_numero, estado) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, usuario.getIdRol());
            ps.setString(2, StringUtils.trimToEmpty(usuario.getUsername()));
            ps.setString(3, passwordHash);
            ps.setString(4, StringUtils.trimToEmpty(usuario.getNombreCompleto()));
            ps.setString(5, StringUtils.trimToEmpty(usuario.getEmail()));
            ps.setString(6, StringUtils.trimToEmpty(usuario.getTelefono()));
            ps.setString(7, StringUtils.defaultIfBlank(usuario.getDocumentoTipo(), "DNI"));
            ps.setString(8, StringUtils.trimToEmpty(usuario.getDocumentoNumero()));
            ps.setString(9, usuario.getEstado());
            ps.executeUpdate();
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    usuario.setIdUsuario(gk.getInt(1));
                }
            }
            return copyUser(usuario);
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al crear usuario", e);
        }
    }

    @Override
    public boolean actualizarEstadoUsuario(int idUsuario, String nuevoEstado) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido");
        Preconditions.checkArgument(StringUtils.isNotBlank(nuevoEstado), "Estado requerido");
        String norm = nuevoEstado.trim().toUpperCase();

        String sql = "UPDATE usuarios SET estado = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, norm);
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar estado usuario", e);
        }
    }

    @Override
    public boolean actualizarRolUsuario(int idUsuario, int nuevoIdRol) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido");
        Preconditions.checkArgument(nuevoIdRol > 0, "ID de rol invalido");

        String sql = "UPDATE usuarios SET id_rol = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, nuevoIdRol);
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar rol usuario", e);
        }
    }

    @Override
    public boolean actualizarPerfil(UsuarioDTO usuario) {
        Preconditions.checkNotNull(usuario, "UsuarioDTO requerido");
        Preconditions.checkArgument(usuario.getIdUsuario() > 0, "ID de usuario invalido");

        String sql = "UPDATE usuarios SET nombre_completo = ?, email = ?, telefono = ?, " +
                     "documento_tipo = ?, documento_numero = ?, fecha_actualizacion = CURRENT_TIMESTAMP " +
                     "WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, StringUtils.trimToEmpty(usuario.getNombreCompleto()));
            ps.setString(2, StringUtils.trimToEmpty(usuario.getEmail()));
            ps.setString(3, StringUtils.trimToEmpty(usuario.getTelefono()));
            ps.setString(4, StringUtils.defaultIfBlank(usuario.getDocumentoTipo(), "DNI"));
            ps.setString(5, StringUtils.trimToEmpty(usuario.getDocumentoNumero()));
            ps.setInt(6, usuario.getIdUsuario());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar perfil usuario", e);
        }
    }

    @Override
    public boolean actualizarPassword(int idUsuario, String nuevoPasswordHash) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido");
        Preconditions.checkArgument(StringUtils.isNotBlank(nuevoPasswordHash), "Nuevo hash requerido");

        String sql = "UPDATE usuarios SET password_hash = ?, fecha_actualizacion = CURRENT_TIMESTAMP WHERE id_usuario = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoPasswordHash);
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error SQL al actualizar password usuario", e);
        }
    }

    private UsuarioDTO mapRow(ResultSet rs) throws SQLException {
        UsuarioDTO u = new UsuarioDTO();
        u.setIdUsuario(rs.getInt("id_usuario"));
        u.setIdRol(rs.getInt("id_rol"));
        u.setRolCodigo(rs.getString("rol_codigo"));
        u.setRolNombre(rs.getString("rol_nombre"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setNombreCompleto(rs.getString("nombre_completo"));
        u.setEmail(rs.getString("email"));
        u.setTelefono(rs.getString("telefono"));
        u.setDocumentoTipo(rs.getString("documento_tipo"));
        u.setDocumentoNumero(rs.getString("documento_numero"));
        u.setEstado(rs.getString("estado"));
        return u;
    }

    private UsuarioDTO copyUser(UsuarioDTO src) {
        UsuarioDTO u = new UsuarioDTO(
                src.getIdUsuario(),
                src.getIdRol(),
                src.getRolCodigo(),
                src.getRolNombre(),
                src.getUsername(),
                src.getNombreCompleto(),
                src.getEmail(),
                src.getEstado()
        );
        u.setPasswordHash(src.getPasswordHash());
        u.setTelefono(src.getTelefono());
        u.setDocumentoTipo(src.getDocumentoTipo());
        u.setDocumentoNumero(src.getDocumentoNumero());
        return u;
    }
}
