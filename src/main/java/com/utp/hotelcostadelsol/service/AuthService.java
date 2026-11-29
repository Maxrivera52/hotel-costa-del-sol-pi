package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.DataAccessException;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.AuditRequestContext;
import com.utp.hotelcostadelsol.security.LoginAttemptLimiter;
import com.utp.hotelcostadelsol.security.PasswordEncoder;
import com.utp.hotelcostadelsol.security.Rol;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Servicio de negocio para la autenticacion de usuarios, control de intentos fallidos,
 * registro publico de clientes, gestion de perfil y auditoria de accesos.
 */
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);
    private static final LoginAttemptLimiter SHARED_LIMITER = new LoginAttemptLimiter();
    /** Un nombre de usuario nunca tiene forma de correo, asi no puede coincidir con el correo de otra cuenta. */
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");

    private final IUsuarioDAO usuarioDAO;
    private final IAuditoriaDAO auditoriaDAO;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public AuthService() {
        this(new UsuarioDAO(), new AuditoriaDAO(), SHARED_LIMITER);
    }

    public AuthService(UsuarioDAO usuarioDAO, IAuditoriaDAO auditoriaDAO) {
        this(usuarioDAO, auditoriaDAO, new LoginAttemptLimiter());
    }

    public AuthService(IUsuarioDAO usuarioDAO, IAuditoriaDAO auditoriaDAO, LoginAttemptLimiter loginAttemptLimiter) {
        this.usuarioDAO = Preconditions.checkNotNull(usuarioDAO, "IUsuarioDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
        this.loginAttemptLimiter = Preconditions.checkNotNull(loginAttemptLimiter, "LoginAttemptLimiter requerido");
    }

    /**
     * Valida credenciales por username o correo, aplicando bloqueo temporal tras intentos fallidos.
     *
     * @param identificador nombre de usuario o correo electronico
     * @param password      contrasena en texto plano
     * @return UsuarioDTO autenticado (sin hash) o null si las credenciales son invalidas
     */
    public UsuarioDTO autenticar(String identificador, String password) {
        String cleanId = StringUtils.trimToEmpty(identificador);
        if (StringUtils.isAnyBlank(cleanId, password)) {
            LOGGER.warn("Intento de autenticacion con credenciales vacias.");
            return null;
        }

        // Los intentos se cuentan por cuenta y por direccion de origen: usuario y correo de una misma
        // cuenta comparten contador, y los fallos de un tercero no bloquean al titular en otra direccion.
        String claveIntentos = claveDeIntentos(cleanId);

        if (loginAttemptLimiter.estaBloqueado(claveIntentos)) {
            registrarAuditoria(null, cleanId, "LOGIN_BLOQUEADO",
                    "Acceso bloqueado temporalmente por exceso de intentos fallidos para '" + cleanId + "'");
            throw new IllegalStateException("Demasiados intentos fallidos. Acceso bloqueado temporalmente por 15 minutos.");
        }

        // La contrasena se compara tal como se escribio: el registro tampoco la recorta
        Optional<UsuarioDTO> opt = usuarioDAO.validarCredenciales(cleanId, password);
        if (opt.isPresent()) {
            loginAttemptLimiter.limpiarIntentos(claveIntentos);
            UsuarioDTO u = opt.get();
            u.setPasswordHash(null);
            registrarAuditoria(u.getIdUsuario(), u.getUsername(), "LOGIN_EXITOSO",
                    "Inicio de sesion exitoso para " + u.getNombreCompleto() + " (" + u.getRolCodigo() + ")");
            return u;
        }

        loginAttemptLimiter.registrarFallo(claveIntentos);
        registrarAuditoria(null, cleanId, "LOGIN_FALLIDO",
                "Credenciales invalidas para identificador '" + cleanId + "' (intento #" + loginAttemptLimiter.obtenerIntentos(claveIntentos) + ")");
        return null;
    }

    private String claveDeIntentos(String identificador) {
        Optional<Integer> idCuenta = usuarioDAO.findIdByIdentificador(identificador);
        String cuenta = (idCuenta != null && idCuenta.isPresent()) ? "cuenta:" + idCuenta.get() : identificador;
        String ip = AuditRequestContext.getClientIp();
        return StringUtils.isBlank(ip) ? cuenta : cuenta + "|" + ip.trim();
    }

    /**
     * Valida el formato del nombre de usuario: 3 a 50 caracteres entre letras, numeros, punto,
     * guion y guion bajo. Al excluir la arroba, un usuario no puede coincidir con el correo de otra cuenta.
     */
    public static void validarNombreUsuario(String username) {
        Preconditions.checkArgument(username != null && USERNAME_PATTERN.matcher(username).matches(),
                "El nombre de usuario debe tener de 3 a 50 caracteres y solo puede contener letras, números, punto, guion y guion bajo.");
    }

    /**
     * Registra en auditoria el cierre de sesion del usuario.
     */
    public void registrarLogout(UsuarioDTO usuario) {
        if (usuario == null) {
            return;
        }
        try {
            registrarAuditoria(usuario.getIdUsuario(), usuario.getUsername(), "LOGOUT",
                    "Cierre de sesion de " + usuario.getNombreCompleto());
        } catch (DataAccessException e) {
            // Salir del sistema nunca debe depender de la base de datos: la sesion se cierra igualmente
            LOGGER.error("No se pudo registrar en bitacora el cierre de sesion de {}: {}", usuario.getUsername(), e.getMessage(), e);
        }
    }

    /**
     * Registra una cuenta publica con rol estricto ROLE_CLIENTE (RN04).
     */
    public UsuarioDTO registrarCliente(String nombreCompleto, String documentoTipo, String documentoNumero,
                                       String email, String telefono, String username, String password) {
        String cleanNombre = StringUtils.trimToEmpty(nombreCompleto);
        String cleanDocTipo = StringUtils.defaultIfBlank(StringUtils.trimToEmpty(documentoTipo), "DNI").toUpperCase();
        String cleanDocNum = StringUtils.trimToEmpty(documentoNumero);
        String cleanEmail = StringUtils.trimToEmpty(email).toLowerCase();
        String cleanTelefono = StringUtils.trimToEmpty(telefono);
        String cleanUser = StringUtils.trimToEmpty(username);

        Preconditions.checkArgument(StringUtils.isNotBlank(cleanNombre), "El nombre completo es obligatorio.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanDocNum), "El numero de documento es obligatorio.");
        Preconditions.checkArgument(esCorreoValido(cleanEmail), "Ingrese un correo electronico valido.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanTelefono), "El telefono es obligatorio.");
        validarNombreUsuario(cleanUser);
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
        nuevo.setIdRol(Rol.ROLE_CLIENTE.getIdRol());
        nuevo.setRolCodigo(Rol.ROLE_CLIENTE.getCodigo());
        nuevo.setRolNombre(Rol.ROLE_CLIENTE.getNombre());
        nuevo.setUsername(cleanUser);
        nuevo.setNombreCompleto(cleanNombre);
        nuevo.setDocumentoTipo(cleanDocTipo);
        nuevo.setDocumentoNumero(cleanDocNum);
        nuevo.setEmail(cleanEmail);
        nuevo.setTelefono(cleanTelefono);
        nuevo.setEstado("ACTIVO");

        UsuarioDTO registrado = usuarioDAO.registrarCliente(nuevo, hash);
        registrado.setPasswordHash(null);

        registrarAuditoria(registrado.getIdUsuario(), registrado.getUsername(), "REGISTRO_CLIENTE",
                "Cuenta cliente creada para " + registrado.getNombreCompleto() + " (" + registrado.getEmail() + ")");
        return registrado;
    }

    /**
     * Obtiene los datos actuales de un usuario sin exponer el hash.
     */
    public Optional<UsuarioDTO> buscarPorId(int idUsuario) {
        return usuarioDAO.findById(idUsuario).map(u -> {
            u.setPasswordHash(null);
            return u;
        });
    }

    /**
     * Actualiza el perfil del usuario autenticado (CU03 / RF03).
     * Exige la contrasena actual cuando cambia el correo electronico o se define una nueva contrasena.
     */
    public UsuarioDTO actualizarPerfil(int idUsuario, String nombreCompleto, String documentoTipo,
                                       String documentoNumero, String email, String telefono,
                                       String passwordActual, String nuevaPassword) {
        Preconditions.checkArgument(idUsuario > 0, "Usuario invalido.");

        UsuarioDTO actual = usuarioDAO.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));

        String cleanNombre = StringUtils.trimToEmpty(nombreCompleto);
        String cleanDocTipo = StringUtils.defaultIfBlank(StringUtils.trimToEmpty(documentoTipo), "DNI").toUpperCase();
        String cleanDocNum = StringUtils.trimToEmpty(documentoNumero);
        String cleanEmail = StringUtils.trimToEmpty(email).toLowerCase();
        String cleanTelefono = StringUtils.trimToEmpty(telefono);

        Preconditions.checkArgument(StringUtils.isNotBlank(cleanNombre), "El nombre completo es obligatorio.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanDocNum), "El numero de documento es obligatorio.");
        Preconditions.checkArgument(esCorreoValido(cleanEmail), "Ingrese un correo electronico valido.");
        Preconditions.checkArgument(StringUtils.isNotBlank(cleanTelefono), "El telefono es obligatorio.");

        if (usuarioDAO.existsByEmail(cleanEmail, idUsuario)) {
            throw new IllegalArgumentException("El correo electronico ya esta asignado a otra cuenta.");
        }
        if (usuarioDAO.existsByDocumento(cleanDocNum, idUsuario)) {
            throw new IllegalArgumentException("El numero de documento ya esta asignado a otra cuenta.");
        }

        boolean cambiaCorreo = !StringUtils.equalsIgnoreCase(actual.getEmail(), cleanEmail);
        boolean cambiaPassword = StringUtils.isNotBlank(nuevaPassword);

        if (cambiaCorreo || cambiaPassword) {
            if (StringUtils.isBlank(passwordActual)
                    || !PasswordEncoder.verifyPassword(passwordActual, actual.getPasswordHash())) {
                throw new IllegalArgumentException("La contraseña actual es incorrecta.");
            }
        }

        if (cambiaPassword) {
            Preconditions.checkArgument(nuevaPassword.length() >= 6,
                    "La nueva contraseña debe tener al menos 6 caracteres.");
        }

        actual.setNombreCompleto(cleanNombre);
        actual.setDocumentoTipo(cleanDocTipo);
        actual.setDocumentoNumero(cleanDocNum);
        actual.setEmail(cleanEmail);
        actual.setTelefono(cleanTelefono);

        boolean ok = usuarioDAO.actualizarPerfil(actual);
        if (!ok) {
            throw new IllegalStateException("No se pudo actualizar los datos del perfil.");
        }

        if (cambiaPassword) {
            String nuevoHash = PasswordEncoder.hashPassword(nuevaPassword);
            if (!usuarioDAO.actualizarPassword(idUsuario, nuevoHash)) {
                throw new IllegalStateException("Sus datos se actualizaron, pero no se pudo guardar la nueva contraseña. Inténtelo nuevamente.");
            }
        }

        registrarAuditoria(idUsuario, actual.getUsername(), "ACTUALIZAR_PERFIL",
                "Perfil actualizado para " + actual.getUsername() + (cambiaPassword ? " (incluye cambio de credenciales)" : ""));

        actual.setPasswordHash(null);
        return actual;
    }

    private boolean esCorreoValido(String email) {
        return StringUtils.isNotBlank(email) && email.contains("@") && email.contains(".")
                && email.indexOf('@') > 0 && email.lastIndexOf('.') > email.indexOf('@') + 1;
    }

    private void registrarAuditoria(Integer idUsuario, String username, String accion, String descripcion) {
        AuditoriaDTO audit = new AuditoriaDTO();
        audit.setIdUsuario(idUsuario);
        audit.setUsername(username);
        audit.setModulo("SEGURIDAD");
        audit.setAccion(accion);
        audit.setDescripcion(descripcion);
        auditoriaDAO.registrarEvento(audit);
    }
}
