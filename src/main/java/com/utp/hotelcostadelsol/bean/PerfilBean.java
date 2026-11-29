package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.service.AuthService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;

/**
 * Managed Bean (@ViewScoped) para la gestion del perfil propio del usuario autenticado (CU03 / RF03).
 */
@Named("perfilBean")
@ViewScoped
public class PerfilBean implements Serializable {
    private static final long serialVersionUID = 1L;

    @Inject
    private LoginBean loginBean;

    private String username;
    private String rolNombre;
    private String nombreCompleto;
    private String documentoTipo = "DNI";
    private String documentoNumero;
    private String email;
    private String telefono;
    private String passwordActual;
    private String nuevaPassword;
    private String confirmarNuevaPassword;

    private final AuthService authService = new AuthService();

    @PostConstruct
    public void init() {
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (sesion == null) {
            return;
        }
        // Si la base de datos no responde se muestran los datos de la sesion y se avisa al usuario
        UsuarioDTO[] actual = {sesion};
        ErrorSistema.cargar(() -> actual[0] = authService.buscarPorId(sesion.getIdUsuario()).orElse(sesion));
        UsuarioDTO u = actual[0];
        this.username = u.getUsername();
        this.rolNombre = u.getRolNombre();
        this.nombreCompleto = u.getNombreCompleto();
        this.documentoTipo = StringUtils.defaultIfBlank(u.getDocumentoTipo(), "DNI");
        this.documentoNumero = u.getDocumentoNumero();
        this.email = u.getEmail();
        this.telefono = u.getTelefono();
    }

    public void guardarPerfil() {
        FacesContext fc = FacesContext.getCurrentInstance();
        String passAct = this.passwordActual;
        String passNueva = this.nuevaPassword;
        String passConf = this.confirmarNuevaPassword;
        this.passwordActual = null;
        this.nuevaPassword = null;
        this.confirmarNuevaPassword = null;

        try {
            UsuarioDTO sesion = obtenerUsuarioSesion();
            if (sesion == null) {
                throw new IllegalStateException("Debe iniciar sesión para actualizar su perfil.");
            }
            if (StringUtils.isNotBlank(passNueva) && !StringUtils.equals(passNueva, passConf)) {
                throw new IllegalArgumentException("La nueva contraseña y su confirmación no coinciden.");
            }

            UsuarioDTO actualizado = authService.actualizarPerfil(
                    sesion.getIdUsuario(),
                    nombreCompleto,
                    documentoTipo,
                    documentoNumero,
                    email,
                    telefono,
                    passAct,
                    passNueva
            );
            if (loginBean != null) {
                loginBean.actualizarUsuarioEnSesion(actualizado);
            } else if (fc != null && fc.getExternalContext() != null) {
                fc.getExternalContext().getSessionMap().put(LoginBean.SESSION_USER_KEY, actualizado);
            }

            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_INFO,
                        "Perfil Actualizado",
                        "Sus datos fueron actualizados correctamente."
                ));
            }
        } catch (Exception e) {
            if (fc != null) {
                ErrorSistema.notificar("Error al Actualizar", e);
            }
        }
    }

    private UsuarioDTO obtenerUsuarioSesion() {
        if (loginBean != null && loginBean.getUsuarioLogueado() != null) {
            return loginBean.getUsuarioLogueado();
        }
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null && fc.getExternalContext() != null) {
            Object attr = fc.getExternalContext().getSessionMap().get(LoginBean.SESSION_USER_KEY);
            if (attr instanceof UsuarioDTO u) {
                return u;
            }
        }
        return null;
    }

    public String getUsername() { return username; }
    public String getRolNombre() { return rolNombre; }
    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }
    public String getDocumentoTipo() { return documentoTipo; }
    public void setDocumentoTipo(String documentoTipo) { this.documentoTipo = documentoTipo; }
    public String getDocumentoNumero() { return documentoNumero; }
    public void setDocumentoNumero(String documentoNumero) { this.documentoNumero = documentoNumero; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getPasswordActual() { return passwordActual; }
    public void setPasswordActual(String passwordActual) { this.passwordActual = passwordActual; }
    public String getNuevaPassword() { return nuevaPassword; }
    public void setNuevaPassword(String nuevaPassword) { this.nuevaPassword = nuevaPassword; }
    public String getConfirmarNuevaPassword() { return confirmarNuevaPassword; }
    public void setConfirmarNuevaPassword(String confirmarNuevaPassword) { this.confirmarNuevaPassword = confirmarNuevaPassword; }
}
