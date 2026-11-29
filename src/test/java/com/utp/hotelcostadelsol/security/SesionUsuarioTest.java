package com.utp.hotelcostadelsol.security;

import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SesionUsuarioTest {

    private UsuarioDTO user(Rol rol) {
        return new UsuarioDTO(7, rol.getIdRol(), rol.getCodigo(), rol.getNombre(), "u", "U", "u@mail.com", "ACTIVO");
    }

    @Test
    @DisplayName("Sin sesion no se concede ningun rol")
    void shouldGrantNothingWithoutSession() {
        assertFalse(SesionUsuario.esAdmin(null));
        assertFalse(SesionUsuario.esPersonalOperativo(null));
        assertFalse(SesionUsuario.esCliente(null));
    }

    @Test
    @DisplayName("Cada rol obtiene solo sus propios permisos")
    void shouldMapEachRoleToItsPermissions() {
        assertTrue(SesionUsuario.esAdmin(user(Rol.ROLE_ADMIN)));
        assertTrue(SesionUsuario.esPersonalOperativo(user(Rol.ROLE_ADMIN)));
        assertFalse(SesionUsuario.esCliente(user(Rol.ROLE_ADMIN)));

        assertFalse(SesionUsuario.esAdmin(user(Rol.ROLE_RECEPCION)));
        assertTrue(SesionUsuario.esPersonalOperativo(user(Rol.ROLE_RECEPCION)));

        assertFalse(SesionUsuario.esAdmin(user(Rol.ROLE_CLIENTE)));
        assertFalse(SesionUsuario.esPersonalOperativo(user(Rol.ROLE_CLIENTE)));
        assertTrue(SesionUsuario.esCliente(user(Rol.ROLE_CLIENTE)));
    }

    @Test
    @DisplayName("Un rol desconocido se trata como cliente, nunca como personal")
    void shouldTreatUnknownRoleAsClient() {
        UsuarioDTO raro = new UsuarioDTO(9, 99, "ROLE_OTRO", "Otro", "x", "X", "x@mail.com", "ACTIVO");
        assertFalse(SesionUsuario.esPersonalOperativo(raro));
        assertTrue(SesionUsuario.esCliente(raro));
    }
}
