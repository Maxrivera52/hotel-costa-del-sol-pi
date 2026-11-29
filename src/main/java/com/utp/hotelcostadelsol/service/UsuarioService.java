package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.ReservaDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.PasswordEncoder;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.security.SessionRevocationRegistry;
import org.apache.commons.lang3.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servicio administrativo para gestion de usuarios, roles, correccion auditada de clientes
 * y consulta de historial de reservas sin eliminacion de registros (CU09 / RF12 / RN09).
 */
public class UsuarioService {

    private final IUsuarioDAO usuarioDAO;
    private final IReservaDAO reservaDAO;
    private final IAuditoriaDAO auditoriaDAO;

    public UsuarioService() {
        this(new UsuarioDAO(), new ReservaDAO(), new AuditoriaDAO());
    }

    public UsuarioService(IUsuarioDAO usuarioDAO, IReservaDAO reservaDAO, IAuditoriaDAO auditoriaDAO) {
        this.usuarioDAO = Preconditions.checkNotNull(usuarioDAO, "IUsuarioDAO requerido");
        this.reservaDAO = Preconditions.checkNotNull(reservaDAO, "IReservaDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
    }

    public List<UsuarioDTO> listarUsuarios(String query, Integer idRol, String estado) {
        return usuarioDAO.findByFiltro(query, idRol, estado).stream()
                .peek(u -> u.setPasswordHash(null))
                .collect(Collectors.toList());
    }

    /**
     * Crea una cuenta de usuario con el rol indicado por el administrador.
     */
    public UsuarioDTO crearUsuario(String nombreCompleto, String docTipo, String docNum,
                                   String email, String telefono, String username,
                                   String password, Rol rol, int idAdmin) {
        Preconditions.checkNotNull(rol, "Debe seleccionar un rol valido.");
        String cleanNombre = StringUtils.trimToEmpty(nombreCompleto);
        String cleanDocTipo = StringUtils.defaultIfBlank(StringUtils.trimToEmpty(docTipo), "DNI").toUpperCase();
        String cleanDocNum = StringUtils.trimToEmpty(docNum);
        String cleanEmail = StringUtils.trimToEmpty(email).toLowerCase();
        String cleanTelefono = StringUtils.trimToEmpty(telefono);
        String cleanUser = StringUtils.trimToEmpty(username);

        Preconditions.checkArgument(StringUtils.isNotBlank(cleanNombre), "El nombre completo es obligatorio.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanDocNum), "El numero de documento es obligatorio.");
        Preconditions.checkArgument(esCorreoValido(cleanEmail), "Ingrese un correo electronico valido.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanTelefono), "El telefono es obligatorio.");
        AuthService.validarNombreUsuario(cleanUser);
        Preconditions.checkArgument(StringUtils.isNotBlank(password) && password.length() >= 6,
                "La contrasena debe tener al menos 6 caracteres.");

        if (usuarioDAO.existsByEmail(cleanEmail, null)) {
            throw new IllegalArgumentException("El correo electronico ya se encuentra registrado.");
        }
        if (usuarioDAO.existsByUsername(cleanUser, null)) {
            throw new IllegalArgumentException("El nombre de usuario ya se encuentra en uso.");
        }
        if (usuarioDAO.existsByDocumento(cleanDocNum, null)) {
            throw new IllegalArgumentException("El numero de documento ya se encuentra registrado.");
        }

        String hash = PasswordEncoder.hashPassword(password);
        UsuarioDTO nuevo = new UsuarioDTO();
        nuevo.setIdRol(rol.getIdRol());
        nuevo.setRolCodigo(rol.getCodigo());
        nuevo.setRolNombre(rol.getNombre());
        nuevo.setUsername(cleanUser);
        nuevo.setNombreCompleto(cleanNombre);
        nuevo.setDocumentoTipo(cleanDocTipo);
        nuevo.setDocumentoNumero(cleanDocNum);
        nuevo.setEmail(cleanEmail);
        nuevo.setTelefono(cleanTelefono);
        nuevo.setEstado("ACTIVO");

        UsuarioDTO guardado = usuarioDAO.crearUsuarioConRol(nuevo, hash);
        guardado.setPasswordHash(null);

        registrarAuditoria(idAdmin, "CREAR_USUARIO",
                "Usuario '" + guardado.getUsername() + "' creado con rol " + rol.getCodigo());
        return guardado;
    }

    /**
     * Corrige datos de identificacion/contacto de un cliente/usuario registrando el motivo (CU09 / RF12).
     * No permite escalar ni cambiar el rol desde esta pantalla.
     */
    public UsuarioDTO corregirDatosCliente(int idUsuario, String nombreCompleto, String docTipo, String docNum,
                                           String email, String telefono, String motivo, int idAdmin) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido.");
        String cleanMotivo = StringUtils.trimToEmpty(motivo);
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanMotivo),
                "Debe indicar el motivo de la correccion para la bitacora de auditoria.");

        UsuarioDTO actual = usuarioDAO.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario/cliente no encontrado."));

        String cleanNombre = StringUtils.trimToEmpty(nombreCompleto);
        String cleanDocTipo = StringUtils.defaultIfBlank(StringUtils.trimToEmpty(docTipo), "DNI").toUpperCase();
        String cleanDocNum = StringUtils.trimToEmpty(docNum);
        String cleanEmail = StringUtils.trimToEmpty(email).toLowerCase();
        String cleanTelefono = StringUtils.trimToEmpty(telefono);

        Preconditions.checkArgument(StringUtils.isNotBlank(cleanNombre), "El nombre completo es obligatorio.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanDocNum), "El numero de documento es obligatorio.");
        Preconditions.checkArgument(esCorreoValido(cleanEmail), "Ingrese un correo electronico valido.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanTelefono), "El telefono es obligatorio.");

        if (usuarioDAO.existsByEmail(cleanEmail, idUsuario)) {
            throw new IllegalArgumentException("El correo electronico ya pertenece a otro usuario.");
        }
        if (usuarioDAO.existsByDocumento(cleanDocNum, idUsuario)) {
            throw new IllegalArgumentException("El numero de documento ya pertenece a otro usuario.");
        }

        actual.setNombreCompleto(cleanNombre);
        actual.setDocumentoTipo(cleanDocTipo);
        actual.setDocumentoNumero(cleanDocNum);
        actual.setEmail(cleanEmail);
        actual.setTelefono(cleanTelefono);

        boolean ok = usuarioDAO.actualizarPerfil(actual);
        if (!ok) {
            throw new IllegalStateException("No se pudo actualizar los datos del usuario.");
        }

        registrarAuditoria(idAdmin, "CORREGIR_CLIENTE",
                "Datos corregidos para '" + actual.getUsername() + "' (ID=" + idUsuario + "). Motivo: " + cleanMotivo);

        actual.setPasswordHash(null);
        return actual;
    }

    /**
     * Activa o desactiva una cuenta conservando todo su historial de reservas y pagos (RN09).
     */
    public boolean cambiarEstadoCuenta(int idUsuario, String nuevoEstado, String motivo, int idAdmin) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido.");
        String normEstado = StringUtils.trimToEmpty(nuevoEstado).toUpperCase();
        Preconditions.checkArgument("ACTIVO".equals(normEstado) || "INACTIVO".equals(normEstado),
                "El estado debe ser ACTIVO o INACTIVO.");
        String cleanMotivo = StringUtils.trimToEmpty(motivo);
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanMotivo),
                "Debe indicar el motivo del cambio de estado.");

        if (idUsuario == idAdmin && "INACTIVO".equals(normEstado)) {
            throw new IllegalStateException("No puede desactivar su propia cuenta de administrador en sesión.");
        }

        UsuarioDTO actual = usuarioDAO.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));

        boolean ok = usuarioDAO.actualizarEstadoUsuario(idUsuario, normEstado);
        if (ok) {
            if ("INACTIVO".equals(normEstado)) {
                // La cuenta desactivada pierde tambien las sesiones que ya tuviera abiertas
                SessionRevocationRegistry.revoke(idUsuario);
            }
            registrarAuditoria(idAdmin, "CAMBIAR_ESTADO_USUARIO",
                    "Cuenta '" + actual.getUsername() + "' cambiada a " + normEstado + ". Motivo: " + cleanMotivo);
        }
        return ok;
    }

    /**
     * Cambia el rol de una cuenta dejando el motivo en la bitacora (CU09 / RF12). El administrador
     * no puede cambiar su propio rol, y la cuenta afectada debe volver a iniciar sesion.
     */
    public boolean cambiarRol(int idUsuario, Rol nuevoRol, String motivo, int idAdmin) {
        Preconditions.checkArgument(idUsuario > 0, "ID de usuario invalido.");
        Preconditions.checkNotNull(nuevoRol, "Debe seleccionar un rol valido.");
        String cleanMotivo = StringUtils.trimToEmpty(motivo);
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanMotivo),
                "Debe indicar el motivo del cambio de rol.");

        if (idUsuario == idAdmin) {
            throw new IllegalStateException("No puede cambiar el rol de su propia cuenta de administrador en sesión.");
        }

        UsuarioDTO actual = usuarioDAO.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));
        if (actual.getIdRol() == nuevoRol.getIdRol()) {
            return false;
        }

        boolean ok = usuarioDAO.actualizarRolUsuario(idUsuario, nuevoRol.getIdRol());
        if (ok) {
            // La sesion abierta conserva el rol anterior: se revoca para que el cambio aplique de inmediato
            SessionRevocationRegistry.revoke(idUsuario);
            registrarAuditoria(idAdmin, "CAMBIAR_ROL_USUARIO",
                    "Cuenta '" + actual.getUsername() + "' cambió de rol " + actual.getRolCodigo()
                            + " a " + nuevoRol.getCodigo() + ". Motivo: " + cleanMotivo);
        }
        return ok;
    }

    /**
     * Consulta el historial completo de reservas de un cliente ordenado de mas reciente a mas antiguo.
     */
    public List<ReservaDTO> consultarHistorialReservasCliente(int idCliente) {
        Preconditions.checkArgument(idCliente > 0, "ID de cliente invalido.");
        return reservaDAO.findAll().stream()
                .filter(r -> r.getIdCliente() != null && r.getIdCliente() == idCliente)
                .sorted(Comparator.comparing(ReservaDTO::getFechaCreacion,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    private boolean esCorreoValido(String email) {
        return StringUtils.isNotBlank(email) && email.contains("@") && email.contains(".")
                && email.indexOf('@') > 0 && email.lastIndexOf('.') > email.indexOf('@') + 1;
    }

    private void registrarAuditoria(int idAdmin, String accion, String descripcion) {
        AuditoriaDTO audit = new AuditoriaDTO();
        audit.setIdUsuario(idAdmin);
        audit.setModulo("USUARIOS");
        audit.setAccion(accion);
        audit.setDescripcion(descripcion);
        auditoriaDAO.registrarEvento(audit);
    }
}
