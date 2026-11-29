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
     * Resuelve la IP real del cliente sin confiar en datos que el propio cliente puede escribir.
     * <ul>
     *   <li>Si la conexion llega directamente desde una direccion publica, esa es la IP del cliente
     *       y la cabecera X-Forwarded-For se ignora.</li>
     *   <li>Si llega desde un proxy de la red interna, se recorre X-Forwarded-For de derecha a
     *       izquierda y se toma la primera direccion publica: es la que agrego el proxy. Lo que el
     *       cliente haya escrito a la izquierda no se usa.</li>
     * </ul>
     * Los valores que no son direcciones IP se descartan.
     */
    public static String resolveClientIp(String xForwardedFor, String remoteAddr) {
        String remote = esDireccionIp(remoteAddr) ? remoteAddr.trim() : null;
        if (remote != null && !esDireccionInterna(remote)) {
            return remote;
        }

        if (StringUtils.isNotBlank(xForwardedFor)) {
            String[] cadena = xForwardedFor.split(",");
            String primeraValida = null;
            for (int i = cadena.length - 1; i >= 0; i--) {
                String candidata = cadena[i].trim();
                if (!esDireccionIp(candidata)) {
                    continue;
                }
                if (!esDireccionInterna(candidata)) {
                    return candidata;
                }
                primeraValida = candidata;
            }
            if (primeraValida != null) {
                // Toda la cadena es interna (cliente de intranet): la mas cercana al origen
                return primeraValida;
            }
        }
        return remote != null ? remote : DEFAULT_IP;
    }

    private static boolean esDireccionIp(String valor) {
        if (StringUtils.isBlank(valor)) {
            return false;
        }
        String v = valor.trim();
        if (v.length() > MAX_IP_LENGTH) {
            return false;
        }
        if (v.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            for (String octeto : v.split("\\.")) {
                if (Integer.parseInt(octeto) > 255) {
                    return false;
                }
            }
            return true;
        }
        return v.contains(":") && v.matches("[0-9a-fA-F:.]+");
    }

    private static boolean esDireccionInterna(String ip) {
        String v = ip.trim().toLowerCase();
        if (v.contains(":")) {
            return v.equals("::1") || v.equals("0:0:0:0:0:0:0:1")
                    || v.startsWith("fc") || v.startsWith("fd") || v.startsWith("fe80");
        }
        String[] o = v.split("\\.");
        int a = Integer.parseInt(o[0]);
        int b = Integer.parseInt(o[1]);
        return a == 10 || a == 127
                || (a == 192 && b == 168)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 169 && b == 254)
                || (a == 100 && b >= 64 && b <= 127);
    }
}
