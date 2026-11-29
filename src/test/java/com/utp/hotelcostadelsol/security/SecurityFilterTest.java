package com.utp.hotelcostadelsol.security;

import com.utp.hotelcostadelsol.bean.LoginBean;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

/**
 * Pruebas del control de acceso perimetral: normalizacion de rutas, RBAC y sesiones revocadas.
 */
class SecurityFilterTest {

    private static final String CTX = "/hotel";

    private final SecurityFilter filter = new SecurityFilter();
    private final HttpServletResponse resp = mock(HttpServletResponse.class);
    private final FilterChain chain = mock(FilterChain.class);

    @AfterEach
    void tearDown() {
        SessionRevocationRegistry.clear();
        AuditRequestContext.clear();
    }

    /** Peticion tal como la entrega el contenedor: servletPath/pathInfo ya normalizados. */
    private HttpServletRequest request(String rawUri, String servletPath, String pathInfo, UsuarioDTO user) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getContextPath()).thenReturn(CTX);
        when(req.getRequestURI()).thenReturn(CTX + rawUri);
        when(req.getServletPath()).thenReturn(servletPath);
        when(req.getPathInfo()).thenReturn(pathInfo);
        when(req.getRemoteAddr()).thenReturn("127.0.0.1");
        when(req.getMethod()).thenReturn("GET");
        if (user != null) {
            HttpSession session = mock(HttpSession.class);
            when(session.getAttribute(LoginBean.SESSION_USER_KEY)).thenReturn(user);
            when(session.getAttribute(LoginBean.SESSION_LOGIN_TS_KEY)).thenReturn(System.currentTimeMillis());
            when(req.getSession(false)).thenReturn(session);
        }
        return req;
    }

    private UsuarioDTO user(int id, Rol rol) {
        return new UsuarioDTO(id, rol.getIdRol(), rol.getCodigo(), rol.getNombre(),
                "user" + id, "Usuario " + id, "user" + id + "@mail.com", "ACTIVO");
    }

    @Test
    @DisplayName("Un visitante sin sesion no puede abrir una vista protegida disfrazandola de recurso estatico")
    void shouldRequireLoginWhenPathParameterMimicsStaticExtension() throws Exception {
        HttpServletRequest req = request("/reservas.xhtml;x=.css", "/reservas.xhtml", null, null);

        filter.doFilter(req, resp, chain);

        verify(resp).sendRedirect(CTX + "/login.xhtml");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("El disfraz de recurso estatico tampoco funciona cuando solo se conoce la URI cruda")
    void shouldRequireLoginWhenOnlyRawUriIsAvailable() throws Exception {
        HttpServletRequest req = request("/usuarios.xhtml;x=.css", null, null, null);

        filter.doFilter(req, resp, chain);

        verify(resp).sendRedirect(CTX + "/login.xhtml");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Un cliente no puede abrir usuarios, reportes ni recepcion por el prefijo /faces")
    void shouldDenyClientOnPrivilegedViewsThroughFacesPrefix() throws Exception {
        for (String view : new String[]{"/usuarios.xhtml", "/reportes.xhtml", "/recepcion.xhtml"}) {
            HttpServletResponse response = mock(HttpServletResponse.class);
            FilterChain localChain = mock(FilterChain.class);
            HttpServletRequest req = request("/faces" + view, "/faces", view, user(3, Rol.ROLE_CLIENTE));

            filter.doFilter(req, response, localChain);

            verify(response).sendRedirect(CTX + "/acceso-denegado.xhtml");
            verify(localChain, never()).doFilter(any(), any());
        }
    }

    @Test
    @DisplayName("Un cliente no puede abrir una vista de administrador codificando la ruta")
    void shouldDenyClientWhenPathIsPercentEncoded() throws Exception {
        HttpServletRequest req = request("/%75suarios.xhtml", null, null, user(3, Rol.ROLE_CLIENTE));

        filter.doFilter(req, resp, chain);

        verify(resp).sendRedirect(CTX + "/acceso-denegado.xhtml");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Recepcion no puede abrir las vistas exclusivas del administrador")
    void shouldDenyReceptionOnAdminViews() throws Exception {
        HttpServletRequest req = request("/reportes.xhtml", "/reportes.xhtml", null, user(2, Rol.ROLE_RECEPCION));

        filter.doFilter(req, resp, chain);

        verify(resp).sendRedirect(CTX + "/acceso-denegado.xhtml");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("El administrador entra a usuarios y el cliente a sus reservas")
    void shouldAllowViewsMatchingRole() throws Exception {
        HttpServletRequest adminReq = request("/usuarios.xhtml", "/usuarios.xhtml", null, user(1, Rol.ROLE_ADMIN));
        filter.doFilter(adminReq, resp, chain);
        verify(chain).doFilter(adminReq, resp);

        HttpServletRequest clientReq = request("/reservas.xhtml", "/reservas.xhtml", null, user(3, Rol.ROLE_CLIENTE));
        filter.doFilter(clientReq, resp, chain);
        verify(chain).doFilter(clientReq, resp);

        verify(resp, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Los recursos estaticos y las vistas publicas no requieren sesion")
    void shouldServeStaticAndPublicWithoutSession() throws Exception {
        HttpServletRequest css = request("/styles/main.css", "/styles/main.css", null, null);
        filter.doFilter(css, resp, chain);
        verify(chain).doFilter(css, resp);

        HttpServletRequest publicView = request("/paquetes.xhtml", "/paquetes.xhtml", null, null);
        filter.doFilter(publicView, resp, chain);
        verify(chain).doFilter(publicView, resp);

        verify(resp, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Una cuenta desactivada pierde su sesion abierta en la siguiente peticion")
    void shouldInvalidateSessionOfRevokedUser() throws Exception {
        HttpServletRequest req = request("/reservas.xhtml", "/reservas.xhtml", null, user(3, Rol.ROLE_CLIENTE));
        HttpSession session = req.getSession(false);
        when(session.getAttribute(LoginBean.SESSION_LOGIN_TS_KEY)).thenReturn(System.currentTimeMillis() - 5_000L);
        SessionRevocationRegistry.revoke(3);

        filter.doFilter(req, resp, chain);

        verify(session).invalidate();
        verify(resp).sendRedirect(CTX + "/login.xhtml");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Un inicio de sesion posterior a la revocacion es valido")
    void shouldAcceptLoginMadeAfterRevocation() throws Exception {
        SessionRevocationRegistry.revoke(3);
        HttpServletRequest req = request("/reservas.xhtml", "/reservas.xhtml", null, user(3, Rol.ROLE_CLIENTE));
        HttpSession session = req.getSession(false);
        when(session.getAttribute(LoginBean.SESSION_LOGIN_TS_KEY)).thenReturn(System.currentTimeMillis() + 5_000L);

        filter.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
        verify(session, never()).invalidate();
    }

    @Test
    @DisplayName("La pagina de error del sistema es publica: un visitante sin sesion puede verla")
    void shouldAllowAnonymousVisitorOnSystemErrorPage() throws Exception {
        HttpServletRequest req = request("/error.xhtml", "/error.xhtml", null, null);

        filter.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
        verify(resp, never()).sendRedirect(anyString());
    }
}
