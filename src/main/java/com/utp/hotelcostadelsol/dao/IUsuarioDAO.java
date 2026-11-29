package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import java.util.Optional;

/**
 * Contrato DAO para autenticacion, registro de clientes y gestion de perfil de usuario.
 */
public interface IUsuarioDAO {

    Optional<UsuarioDTO> validarCredenciales(String identificador, String plainPassword);

    Optional<UsuarioDTO> findById(int idUsuario);

    boolean existsByEmail(String email, Integer excludeUserId);

    boolean existsByUsername(String username, Integer excludeUserId);

    boolean existsByDocumento(String documentoNumero, Integer excludeUserId);

    UsuarioDTO registrarCliente(UsuarioDTO usuario, String passwordHash);

    boolean actualizarPerfil(UsuarioDTO usuario);

    boolean actualizarPassword(int idUsuario, String nuevoPasswordHash);
}
