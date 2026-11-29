package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.service.AuthService;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;

/**
 * Managed Bean (@ViewScoped) para el registro publico de cuentas de clientes (CU01 / RF01).
 */
@Named("registroBean")
@ViewScoped
public class RegistroBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private String nombreCompleto;
    private String documentoTipo = "DNI";
    private String documentoNumero;
    private String email;
    private String telefono;
    private String username;
    private String password;
    private String confirmarPassword;
    private boolean registroExitoso = false;

    private final AuthService authService = new AuthService();

    public void registrar() {
        FacesContext fc = FacesContext.getCurrentInstance();
        String rawPass = this.password;
        String rawConfirm = this.confirmarPassword;
        this.password = null;
        this.confirmarPassword = null;

        try {
            if (!StringUtils.equals(rawPass, rawConfirm)) {
                throw new IllegalArgumentException("Las contraseñas ingresadas no coinciden.");
            }
            UsuarioDTO creado = authService.registrarCliente(
                    nombreCompleto, documentoTipo, documentoNumero, email, telefono, username, rawPass
            );
            this.registroExitoso = true;
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_INFO,
                        "Cuenta Creada",
                        "Registro exitoso para " + creado.getNombreCompleto() + ". Ya puede iniciar sesión."
                ));
            }
        } catch (Exception e) {
            this.registroExitoso = false;
            if (fc != null) {
                fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, "Error de Registro", e.getMessage()));
            }
        }
    }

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
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getConfirmarPassword() { return confirmarPassword; }
    public void setConfirmarPassword(String confirmarPassword) { this.confirmarPassword = confirmarPassword; }
    public boolean isRegistroExitoso() { return registroExitoso; }
}
