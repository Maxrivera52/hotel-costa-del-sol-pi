package com.utp.hotelcostadelsol.security;

import org.apache.commons.lang3.StringUtils;

/**
 * Contexto por hilo (ThreadLocal) que propaga la direccion IP real del cliente HTTP
 * desde SecurityFilter hasta AuditoriaDAO (RI06), garantizando limpieza tras cada peticion.
 */
public final class AuditRequestContext {

    private static final int MAX_IP_LENGTH = 45;
    private static final String DEFAULT_IP = "127.0.0.1";
    private static final ThreadLocal<String> CLIENT_IP = new ThreadLocal<>();

    private AuditRequestContext() {
    }

    public static void setClientIp(String ipAddress) {
        if (StringUtils.isBlank(ipAddress)) {
            CLIENT_IP.remove();
            return;
        }
        String clean = StringUtils.left(ipAddress.trim(), MAX_IP_LENGTH);
        CLIENT_IP.set(clean);
    }

    public static String getClientIp() {
        return CLIENT_IP.get();
    }

    public static void clear() {
        CLIENT_IP.remove();
    }

    /**
     * Resuelve la IP real priorizando la cabecera X-Forwarded-For sobre remoteAddr.
     */
    public static String resolveClientIp(String xForwardedFor, String remoteAddr) {
        String candidate = null;
        if (StringUtils.isNotBlank(xForwardedFor)) {
            String firstSegment = StringUtils.substringBefore(xForwardedFor, ",");
            if (StringUtils.isNotBlank(firstSegment)) {
                candidate = firstSegment.trim();
            }
        }
        if (StringUtils.isBlank(candidate) && StringUtils.isNotBlank(remoteAddr)) {
            candidate = remoteAddr.trim();
        }
        if (StringUtils.isBlank(candidate)) {
            return DEFAULT_IP;
        }
        return StringUtils.left(candidate, MAX_IP_LENGTH);
    }
}
