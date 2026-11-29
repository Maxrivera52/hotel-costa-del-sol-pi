package com.utp.hotelcostadelsol.security;

import com.google.common.collect.ImmutableSet;
import com.utp.hotelcostadelsol.bean.LoginBean;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Filtro de seguridad perimetral HTTP que inyecta cabeceras de proteccion OWASP,
 * aplica el control de acceso basado en roles (RBAC: ROLE_ADMIN, ROLE_RECEPCION, ROLE_CLIENTE)
 * y registra accesos con Logback (SLF4J) utilizando colecciones inmutables de Google Guava.
 */
@WebFilter(urlPatterns = "/*", dispatcherTypes = {DispatcherType.REQUEST, DispatcherType.FORWARD})
public class SecurityFilter extends HttpFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityFilter.class);

    private static final Set<String> STATIC_EXTENSIONS = ImmutableSet.of(
            ".css", ".js", ".jpg", ".jpeg", ".png", ".gif", ".ico", ".svg", ".woff", ".woff2", ".mp4", ".mp3"
    );

    private static final Set<String> STATIC_PREFIXES = ImmutableSet.of(
            "/jakarta.faces.resource/", "/resources/", "/image/", "/styles/", "/scripts/", "/video/", "/audio/"
    );

    private static final Set<String> PUBLIC_VIEWS = ImmutableSet.of(
            "/", "/index.xhtml", "/index.html", "/servicios.xhtml", "/paquetes.xhtml",
            "/restaurante.xhtml", "/acerca.xhtml", "/contacto.xhtml", "/login.xhtml",
            "/registro.xhtml", "/acceso-denegado.xhtml", "/error.xhtml"
    );

    /** Vistas reservadas al Administrador. */
    private static final Set<String> ADMIN_ONLY_VIEWS = ImmutableSet.of("/usuarios.xhtml", "/reportes.xhtml");

    /** Vistas reservadas al personal operativo (Administrador y Recepcion). */
    private static final Set<String> STAFF_ONLY_VIEWS = ImmutableSet.of("/recepcion.xhtml");

    private static final String FACES_PREFIX = "/faces";
    private static final String FACES_RESOURCE_PREFIX = "/jakarta.faces.resource/";

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        String clientIp = AuditRequestContext.resolveClientIp(
                request.getHeader("X-Forwarded-For"), request.getRemoteAddr());
        AuditRequestContext.setClientIp(clientIp);
        try {
            // 1. Cabeceras de seguridad recomendadas (OWASP)
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("X-Frame-Options", "SAMEORIGIN");
            response.setHeader("X-XSS-Protection", "1; mode=block");
            response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

            String path = extractPath(request);
            if (isStaticResource(path)) {
                chain.doFilter(request, response);
                return;
            }

            response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
            LOGGER.debug("Peticion HTTP segura procesada: [{}] {} | IP={}", request.getMethod(), path, clientIp);

            // 2. Permitir vistas publicas del portal hotelero
            if (isPublicView(path)) {
                chain.doFilter(request, response);
                return;
            }

            // 3. Verificar autenticacion para vistas protegidas (habitaciones, reservas, recepcion)
            UsuarioDTO loggedUser = getLoggedUser(request);
            String contextPath = request.getContextPath() != null ? request.getContextPath() : "";

            if (loggedUser == null) {
                LOGGER.warn("Intento de acceso no autenticado a ruta protegida: {} | IP={}", path, clientIp);
                response.sendRedirect(contextPath + "/login.xhtml");
                return;
            }

            // 3.1. Sesiones abiertas antes de desactivar la cuenta o cambiar su rol dejan de ser validas
            if (isSessionRevoked(request, loggedUser)) {
                LOGGER.warn("Sesion revocada para usuario '{}' (cuenta desactivada o rol modificado) | IP={}",
                        loggedUser.getUsername(), clientIp);
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                response.sendRedirect(contextPath + "/login.xhtml");
                return;
            }

            // 4. Control de Acceso Basado en Roles (RBAC)
            Rol userRol = resolveRol(loggedUser);
            if (ADMIN_ONLY_VIEWS.contains(path) && userRol != Rol.ROLE_ADMIN) {
                LOGGER.warn("Acceso denegado RBAC (solo ADMIN) para usuario '{}' ({}) en ruta: {}",
                        loggedUser.getUsername(), userRol, path);
                response.sendRedirect(contextPath + "/acceso-denegado.xhtml");
                return;
            }
            if (STAFF_ONLY_VIEWS.contains(path) && userRol != Rol.ROLE_ADMIN && userRol != Rol.ROLE_RECEPCION) {
                LOGGER.warn("Acceso denegado RBAC para usuario '{}' ({}) en ruta: {}",
                        loggedUser.getUsername(), userRol, path);
                response.sendRedirect(contextPath + "/acceso-denegado.xhtml");
                return;
            }

            chain.doFilter(request, response);
        } finally {
            AuditRequestContext.clear();
        }
    }

    /**
     * Devuelve la ruta de la vista solicitada en forma canonica: sin contexto, sin parametros
     * de ruta (";x=..."), decodificada, sin el prefijo "/faces" y en minusculas. Todas las
     * decisiones de acceso se toman sobre esta ruta, que es la misma que resuelve FacesServlet.
     */
    String extractPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String pathInfo = request.getPathInfo();
        String path;
        if (servletPath != null && (!servletPath.isEmpty() || pathInfo != null)) {
            // El contenedor ya decodifico la ruta y descarto los parametros de ruta
            path = servletPath + (pathInfo != null ? pathInfo : "");
        } else {
            path = request.getRequestURI() != null ? request.getRequestURI() : "/";
            String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
            }
            path = decode(stripPathParameters(path));
        }

        path = stripPathParameters(path).replace('\\', '/').replaceAll("/{2,}", "/");
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        String lower = path.toLowerCase(Locale.ROOT);
        while (lower.equals(FACES_PREFIX) || lower.startsWith(FACES_PREFIX + "/")) {
            lower = lower.substring(FACES_PREFIX.length());
            if (lower.isEmpty()) {
                lower = "/";
            }
        }
        return lower;
    }

    private String stripPathParameters(String path) {
        StringBuilder clean = new StringBuilder(path.length());
        boolean insideParameter = false;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c == '/') {
                insideParameter = false;
                clean.append(c);
            } else if (c == ';') {
                insideParameter = true;
            } else if (!insideParameter) {
                clean.append(c);
            }
        }
        return clean.toString();
    }

    private String decode(String path) {
        try {
            return URLDecoder.decode(path.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformed) {
            // Ruta mal codificada: se conserva tal cual y cae en la rama protegida por defecto
            return path;
        }
    }

    /**
     * Un recurso es estatico solo si no es una vista Facelets ni contiene saltos de directorio,
     * y ademas vive bajo un prefijo estatico o termina en una extension estatica conocida.
     */
    private boolean isStaticResource(String path) {
        if (path == null || path.contains("..")) {
            return false;
        }
        // Los recursos JSF se sirven como /jakarta.faces.resource/archivo.css.xhtml y nunca son vistas
        if (path.startsWith(FACES_RESOURCE_PREFIX)) {
            return true;
        }
        if (path.contains(".xhtml")) {
            return false;
        }
        for (String prefix : STATIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        for (String ext : STATIC_EXTENSIONS) {
            if (path.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPublicView(String path) {
        if (path == null || path.isEmpty()) {
            return true;
        }
        return PUBLIC_VIEWS.contains(path);
    }

    private boolean isSessionRevoked(HttpServletRequest request, UsuarioDTO user) {
        HttpSession session = request.getSession(false);
        Object loginTs = session != null ? session.getAttribute(LoginBean.SESSION_LOGIN_TS_KEY) : null;
        return SessionRevocationRegistry.isRevoked(user.getIdUsuario(), loginTs instanceof Long ts ? ts : null);
    }

    private UsuarioDTO getLoggedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object attr = session.getAttribute(LoginBean.SESSION_USER_KEY);
        if (attr instanceof UsuarioDTO user) {
            return user;
        }
        return null;
    }

    private Rol resolveRol(UsuarioDTO user) {
        Rol byCode = Rol.fromCodigo(user.getRolCodigo());
        if (byCode != null) {
            return byCode;
        }
        if (user.getIdRol() == Rol.ROLE_ADMIN.getIdRol()) {
            return Rol.ROLE_ADMIN;
        }
        if (user.getIdRol() == Rol.ROLE_RECEPCION.getIdRol()) {
            return Rol.ROLE_RECEPCION;
        }
        return Rol.ROLE_CLIENTE;
    }
}
