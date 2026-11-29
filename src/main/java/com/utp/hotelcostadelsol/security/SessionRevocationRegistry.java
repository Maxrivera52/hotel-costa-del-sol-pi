package com.utp.hotelcostadelsol.security;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro en memoria de cuentas cuyas sesiones abiertas dejaron de ser validas
 * (cuenta desactivada o rol modificado). SecurityFilter invalida toda sesion iniciada
 * antes del instante de revocacion; un inicio de sesion posterior vuelve a ser valido.
 */
public final class SessionRevocationRegistry {

    private static final Map<Integer, Long> REVOKED_AT = new ConcurrentHashMap<>();

    private SessionRevocationRegistry() {
    }

    /** Invalida las sesiones del usuario iniciadas hasta este momento. */
    public static void revoke(int idUsuario) {
        if (idUsuario > 0) {
            REVOKED_AT.put(idUsuario, System.currentTimeMillis());
        }
    }

    /**
     * Indica si una sesion iniciada en {@code loginTimestamp} quedo revocada.
     * Una sesion sin marca de inicio se considera revocada cuando existe una revocacion.
     */
    public static boolean isRevoked(int idUsuario, Long loginTimestamp) {
        Long revokedAt = REVOKED_AT.get(idUsuario);
        if (revokedAt == null) {
            return false;
        }
        return loginTimestamp == null || loginTimestamp <= revokedAt;
    }

    public static void clear() {
        REVOKED_AT.clear();
    }
}
