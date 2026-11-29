package com.utp.hotelcostadelsol.security;

import com.utp.hotelcostadelsol.bean.LoginBean;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import jakarta.faces.context.FacesContext;

/**
 * Punto unico para resolver el usuario autenticado y su rol desde los Managed Beans.
 * Sin sesion no se concede ningun permiso: los beans deben negar la operacion.
 */
public final class SesionUsuario {

    private SesionUsuario() {
    }

    /** Usuario autenticado en la peticion JSF en curso, o null si no hay sesion. */
    public static UsuarioDTO actual() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return null;
        }
        Object attr = fc.getExternalContext().getSessionMap().get(LoginBean.SESSION_USER_KEY);
        return (attr instanceof UsuarioDTO u) ? u : null;
    }

    /** Rol efectivo: por codigo, luego por id; un rol desconocido se trata como cliente. */
    public static Rol rolDe(UsuarioDTO usuario) {
        if (usuario == null) {
            return null;
        }
        Rol porCodigo = Rol.fromCodigo(usuario.getRolCodigo());
        if (porCodigo != null) {
            return porCodigo;
        }
        if (usuario.getIdRol() == Rol.ROLE_ADMIN.getIdRol()) {
            return Rol.ROLE_ADMIN;
        }
        if (usuario.getIdRol() == Rol.ROLE_RECEPCION.getIdRol()) {
            return Rol.ROLE_RECEPCION;
        }
        return Rol.ROLE_CLIENTE;
    }

    public static boolean esAdmin(UsuarioDTO usuario) {
        return rolDe(usuario) == Rol.ROLE_ADMIN;
    }

    public static boolean esPersonalOperativo(UsuarioDTO usuario) {
        Rol rol = rolDe(usuario);
        return rol == Rol.ROLE_ADMIN || rol == Rol.ROLE_RECEPCION;
    }

    public static boolean esCliente(UsuarioDTO usuario) {
        return rolDe(usuario) == Rol.ROLE_CLIENTE;
    }
}
