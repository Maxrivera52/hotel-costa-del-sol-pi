package com.utp.hotelcostadelsol.security;

import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias para AuditRequestContext, propagacion de IP real en SecurityFilter y AuditoriaDAO.
 */
class AuditRequestContextTest {

    @AfterEach
    void tearDown() {
        AuditRequestContext.clear();
    }

    @Test
    @DisplayName("Debe resolver IP real desde X-Forwarded-For, fallback a remoteAddr y por defecto 127.0.0.1")
    void shouldResolveClientIpCorrectly() {
        assertEquals("200.48.10.25",
                AuditRequestContext.resolveClientIp("200.48.10.25, 10.0.0.1", "192.168.1.50"));
        assertEquals("192.168.1.50",
                AuditRequestContext.resolveClientIp("  ", "192.168.1.50"));
        assertEquals("127.0.0.1",
                AuditRequestContext.resolveClientIp(null, ""));
        assertEquals(45,
                AuditRequestContext.resolveClientIp("12345678901234567890123456789012345678901234567890", null).length());
    }

    @Test
    @DisplayName("SecurityFilter debe propagar IP real durante la peticion y limpiar ThreadLocal al finalizar")
    void shouldBindAndClearIpInSecurityFilter() throws Exception {
        SecurityFilter filter = new SecurityFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        when(req.getHeader("X-Forwarded-For")).thenReturn("181.65.120.44, 172.16.0.2");
        when(req.getRemoteAddr()).thenReturn("127.0.0.1");
        when(req.getContextPath()).thenReturn("/hotel");
        when(req.getRequestURI()).thenReturn("/hotel/paquetes.xhtml");
        when(req.getMethod()).thenReturn("GET");

        final String[] capturedIp = new String[1];
        FilterChain chain = (request, response) -> capturedIp[0] = AuditRequestContext.getClientIp();

        filter.doFilter(req, resp, chain);

        assertEquals("181.65.120.44", capturedIp[0]);
        assertNull(AuditRequestContext.getClientIp(), "El ThreadLocal debe limpiarse al salir del filtro");
    }

    @Test
    @DisplayName("AuditoriaDAO debe resolver IP desde AuditRequestContext cuando ipAddress no fue especificado")
    void shouldUseContextIpInAuditoriaDaoWhenBlank() {
        AuditRequestContext.setClientIp("190.42.88.19");
        AuditoriaDAO dao = new AuditoriaDAO();
        AuditoriaDTO dto = new AuditoriaDTO();
        dto.setModulo("SEGURIDAD");
        dto.setAccion("TEST_IP_AUDIT");
        dto.setDescripcion("Prueba de propagacion de IP real desde contexto ThreadLocal");

        dao.registrarEvento(dto);

        assertEquals("190.42.88.19", dto.getIpAddress());
    }
}
