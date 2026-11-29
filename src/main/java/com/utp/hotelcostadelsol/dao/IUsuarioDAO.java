package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import java.util.List;
import java.util.Optional;

/**
 * Contrato DAO para autenticacion, registro de clientes, administracion de usuarios y perfil.
 */
public interface IUsuarioDAO {

    Optional<UsuarioDTO> validarCredenciales(String identificador, String plainPassword);

    Optional<UsuarioDTO> findById(int idUsuario);

    /**
     * Resuelve el ID de la cuenta a la que pertenece un identificador de acceso (usuario o correo),
     * exista o no una contrasena valida. Permite contar los intentos fallidos por cuenta.
     */
    Optional<Integer> findIdByIdentificador(String identificador);

    List<UsuarioDTO> findAll();

    List<UsuarioDTO> findByFiltro(String query, Integer idRol, String estado);

    boolean existsByEmail(String email, Integer excludeUserId);

    boolean existsByUsername(String username, Integer excludeUserId);

    boolean existsByDocumento(String documentoNumero, Integer excludeUserId);

    UsuarioDTO registrarCliente(UsuarioDTO usuario, String passwordHash);

    UsuarioDTO crearUsuarioConRol(UsuarioDTO usuario, String passwordHash);

    boolean actualizarPerfil(UsuarioDTO usuario);

    boolean actualizarPassword(int idUsuario, String nuevoPasswordHash);

    boolean actualizarEstadoUsuario(int idUsuario, String nuevoEstado);

    boolean actualizarRolUsuario(int idUsuario, int nuevoIdRol);
}
