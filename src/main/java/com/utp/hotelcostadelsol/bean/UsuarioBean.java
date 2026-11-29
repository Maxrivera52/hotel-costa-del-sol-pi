package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.config.PaginacionConfig;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import com.utp.hotelcostadelsol.service.UsuarioService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Managed Bean (@ViewScoped) para administracion de usuarios, roles, clientes y su historial (CU09 / RF12).
 */
@Named("usuarioBean")
@ViewScoped
public class UsuarioBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<UsuarioDTO> listaUsuarios = new ArrayList<>();
    private final Paginador<UsuarioDTO> paginadorUsuarios = new Paginador<>();
    private String filtroTexto = "";
    private Integer filtroIdRol = 0;
    private String filtroEstado = "";

    // Nuevo usuario
    private String nuevoNombre;
    private String nuevoDocTipo = "DNI";
    private String nuevoDocNum;
    private String nuevoEmail;
    private String nuevoTelefono;
    private String nuevoUsername;
    private String nuevoPassword;
    private String nuevoRolCodigo = Rol.ROLE_RECEPCION.getCodigo();

    // Edicion auditada de datos y rol
    private UsuarioDTO usuarioEnEdicion;
    private String motivoEdicion;
    private String rolEdicionCodigo;

    // Historial del cliente
    private UsuarioDTO usuarioHistorial;
    private List<ReservaDTO> historialReservas = new ArrayList<>();
    private final Paginador<ReservaDTO> paginadorHistorial = new Paginador<>(PaginacionConfig.getCompactPageSize());

    private final UsuarioService usuarioService = new UsuarioService();

    @PostConstruct
    public void init() {
        ErrorSistema.cargar(this::cargarDatos);
    }

    public void cargarDatos() {
        if (!tieneRolAdmin()) {
            // Los datos personales de las cuentas solo se cargan para el Administrador
            this.listaUsuarios = new ArrayList<>();
            this.paginadorUsuarios.reiniciar(Collections.emptyList());
            return;
        }
        this.listaUsuarios = usuarioService.listarUsuarios(filtroTexto, filtroIdRol, filtroEstado);
        this.paginadorUsuarios.actualizar(this.listaUsuarios);
    }

    public void filtrar() {
        cargarDatos();
        this.paginadorUsuarios.irAPagina(1);
    }

    public void limpiarFiltros() {
        this.filtroTexto = "";
        this.filtroIdRol = 0;
        this.filtroEstado = "";
        cargarDatos();
        this.paginadorUsuarios.irAPagina(1);
    }

    public void crearUsuario() {
        if (!tieneRolAdmin()) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Acceso Denegado", "Solo el Administrador puede crear cuentas.");
            return;
        }
        String rawPass = this.nuevoPassword;
        this.nuevoPassword = null;
        try {
            Rol rol = Rol.fromCodigo(nuevoRolCodigo);
            UsuarioDTO creado = usuarioService.crearUsuario(
                    nuevoNombre, nuevoDocTipo, nuevoDocNum, nuevoEmail, nuevoTelefono,
                    nuevoUsername, rawPass, rol, obtenerIdActor()
            );
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Usuario Creado",
                    "Cuenta '" + creado.getUsername() + "' registrada con rol " + creado.getRolNombre() + ".");
            limpiarFormularioNuevo();
            cargarDatos();
        } catch (Exception e) {
            ErrorSistema.notificar("Error de Validación", e);
        }
    }

    public void seleccionarParaEditar(UsuarioDTO u) {
        if (!tieneRolAdmin() || u == null) {
            return;
        }
        UsuarioDTO copia = new UsuarioDTO(
                u.getIdUsuario(), u.getIdRol(), u.getRolCodigo(), u.getRolNombre(),
                u.getUsername(), u.getNombreCompleto(), u.getEmail(), u.getEstado()
        );
        copia.setTelefono(u.getTelefono());
        copia.setDocumentoTipo(u.getDocumentoTipo() != null ? u.getDocumentoTipo() : "DNI");
        copia.setDocumentoNumero(u.getDocumentoNumero());
        this.usuarioEnEdicion = copia;
        this.motivoEdicion = "";
        this.rolEdicionCodigo = SesionUsuario.rolDe(u).getCodigo();
    }

    public void guardarEdicion() {
        if (!tieneRolAdmin() || usuarioEnEdicion == null) {
            return;
        }
        try {
            usuarioService.corregirDatosCliente(
                    usuarioEnEdicion.getIdUsuario(),
                    usuarioEnEdicion.getNombreCompleto(),
                    usuarioEnEdicion.getDocumentoTipo(),
                    usuarioEnEdicion.getDocumentoNumero(),
                    usuarioEnEdicion.getEmail(),
                    usuarioEnEdicion.getTelefono(),
                    motivoEdicion,
                    obtenerIdActor()
            );
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Datos Actualizados",
                    "Información de '" + usuarioEnEdicion.getUsername() + "' corregida y auditada.");

            // Cambio de rol (CU09): solo si el administrador eligio un rol distinto al actual
            Rol rolElegido = Rol.fromCodigo(rolEdicionCodigo);
            if (rolElegido != null && rolElegido != SesionUsuario.rolDe(usuarioEnEdicion)) {
                if (usuarioService.cambiarRol(usuarioEnEdicion.getIdUsuario(), rolElegido, motivoEdicion, obtenerIdActor())) {
                    agregarMensaje(FacesMessage.SEVERITY_INFO, "Rol Actualizado",
                            "La cuenta '" + usuarioEnEdicion.getUsername() + "' ahora tiene el rol "
                                    + rolElegido.getNombre() + ". Deberá iniciar sesión nuevamente.");
                }
            }
            this.usuarioEnEdicion = null;
            this.motivoEdicion = null;
            this.rolEdicionCodigo = null;
            cargarDatos();
        } catch (Exception e) {
            ErrorSistema.notificar("Error al Actualizar", e);
        }
    }

    public void cancelarEdicion() {
        this.usuarioEnEdicion = null;
        this.motivoEdicion = null;
        this.rolEdicionCodigo = null;
    }

    public void cambiarEstado(UsuarioDTO u) {
        if (!tieneRolAdmin() || u == null) {
            return;
        }
        String destino = "ACTIVO".equalsIgnoreCase(u.getEstado()) ? "INACTIVO" : "ACTIVO";
        try {
            usuarioService.cambiarEstadoCuenta(
                    u.getIdUsuario(), destino,
                    "Cambio administrativo de estado desde panel de usuarios (" + u.getEstado() + " -> " + destino + ")",
                    obtenerIdActor()
            );
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Estado Actualizado",
                    "La cuenta '" + u.getUsername() + "' pasó a estado " + destino + ".");
            cargarDatos();
        } catch (Exception e) {
            ErrorSistema.notificar("Operación Rechazada", e);
        }
    }

    public void verHistorial(UsuarioDTO u) {
        if (!tieneRolAdmin() || u == null) {
            return;
        }
        // Primero se consulta: si la lectura falla, no queda un usuario con el historial de otro
        List<ReservaDTO> historial = usuarioService.consultarHistorialReservasCliente(u.getIdUsuario());
        this.usuarioHistorial = u;
        this.historialReservas = historial;
        this.paginadorHistorial.reiniciar(historial);
    }

    public void cerrarHistorial() {
        this.usuarioHistorial = null;
        this.historialReservas = new ArrayList<>();
        this.paginadorHistorial.reiniciar(Collections.emptyList());
    }

    private void limpiarFormularioNuevo() {
        this.nuevoNombre = null;
        this.nuevoDocTipo = "DNI";
        this.nuevoDocNum = null;
        this.nuevoEmail = null;
        this.nuevoTelefono = null;
        this.nuevoUsername = null;
        this.nuevoPassword = null;
        this.nuevoRolCodigo = Rol.ROLE_RECEPCION.getCodigo();
    }

    private boolean tieneRolAdmin() {
        return SesionUsuario.esAdmin(SesionUsuario.actual());
    }

    /** Solo se invoca tras validar el rol Administrador, por lo que siempre existe un usuario en sesion. */
    private int obtenerIdActor() {
        UsuarioDTO u = SesionUsuario.actual();
        if (u == null || u.getIdUsuario() <= 0) {
            throw new IllegalStateException("La sesión expiró. Inicie sesión nuevamente.");
        }
        return u.getIdUsuario();
    }

    private void agregarMensaje(FacesMessage.Severity sev, String resumen, String detalle) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(sev, resumen, detalle));
        }
    }

    public List<UsuarioDTO> getListaUsuarios() { return listaUsuarios; }
    public Paginador<UsuarioDTO> getPaginadorUsuarios() { return paginadorUsuarios; }
    public Paginador<ReservaDTO> getPaginadorHistorial() { return paginadorHistorial; }
    public String getFiltroTexto() { return filtroTexto; }
    public void setFiltroTexto(String filtroTexto) { this.filtroTexto = filtroTexto; }
    public Integer getFiltroIdRol() { return filtroIdRol; }
    public void setFiltroIdRol(Integer filtroIdRol) { this.filtroIdRol = filtroIdRol; }
    public String getFiltroEstado() { return filtroEstado; }
    public void setFiltroEstado(String filtroEstado) { this.filtroEstado = filtroEstado; }
    public String getNuevoNombre() { return nuevoNombre; }
    public void setNuevoNombre(String nuevoNombre) { this.nuevoNombre = nuevoNombre; }
    public String getNuevoDocTipo() { return nuevoDocTipo; }
    public void setNuevoDocTipo(String nuevoDocTipo) { this.nuevoDocTipo = nuevoDocTipo; }
    public String getNuevoDocNum() { return nuevoDocNum; }
    public void setNuevoDocNum(String nuevoDocNum) { this.nuevoDocNum = nuevoDocNum; }
    public String getNuevoEmail() { return nuevoEmail; }
    public void setNuevoEmail(String nuevoEmail) { this.nuevoEmail = nuevoEmail; }
    public String getNuevoTelefono() { return nuevoTelefono; }
    public void setNuevoTelefono(String nuevoTelefono) { this.nuevoTelefono = nuevoTelefono; }
    public String getNuevoUsername() { return nuevoUsername; }
    public void setNuevoUsername(String nuevoUsername) { this.nuevoUsername = nuevoUsername; }
    public String getNuevoPassword() { return nuevoPassword; }
    public void setNuevoPassword(String nuevoPassword) { this.nuevoPassword = nuevoPassword; }
    public String getNuevoRolCodigo() { return nuevoRolCodigo; }
    public void setNuevoRolCodigo(String nuevoRolCodigo) { this.nuevoRolCodigo = nuevoRolCodigo; }
    public UsuarioDTO getUsuarioEnEdicion() { return usuarioEnEdicion; }
    public String getMotivoEdicion() { return motivoEdicion; }
    public void setMotivoEdicion(String motivoEdicion) { this.motivoEdicion = motivoEdicion; }
    public String getRolEdicionCodigo() { return rolEdicionCodigo; }
    public void setRolEdicionCodigo(String rolEdicionCodigo) { this.rolEdicionCodigo = rolEdicionCodigo; }
    public UsuarioDTO getUsuarioHistorial() { return usuarioHistorial; }
    public List<ReservaDTO> getHistorialReservas() { return historialReservas; }
}
