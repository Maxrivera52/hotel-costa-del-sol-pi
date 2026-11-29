package com.utp.hotelcostadelsol.security;

import com.google.common.base.Preconditions;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import org.apache.commons.lang3.StringUtils;

import java.util.concurrent.TimeUnit;

/**
 * Limitador de intentos fallidos de inicio de sesion basado en Google Guava CacheBuilder.
 * Bloquea temporalmente un identificador tras superar el umbral configurado.
 */
public class LoginAttemptLimiter {

    public static final int DEFAULT_MAX_ATTEMPTS = 5;
    public static final long DEFAULT_LOCK_MINUTES = 15L;

    private final int maxAttempts;
    private final Cache<String, Integer> attemptsCache;

    public LoginAttemptLimiter() {
        this(DEFAULT_MAX_ATTEMPTS, DEFAULT_LOCK_MINUTES);
    }

    public LoginAttemptLimiter(int maxAttempts, long lockMinutes) {
        Preconditions.checkArgument(maxAttempts > 0, "El maximo de intentos debe ser positivo");
        Preconditions.checkArgument(lockMinutes > 0, "La duracion de bloqueo debe ser positiva");
        this.maxAttempts = maxAttempts;
        this.attemptsCache = CacheBuilder.newBuilder()
                .expireAfterWrite(lockMinutes, TimeUnit.MINUTES)
                .maximumSize(10_000)
                .build();
    }

    public boolean estaBloqueado(String key) {
        String normalized = normalizeKey(key);
        if (normalized.isEmpty()) {
            return false;
        }
        Integer count = attemptsCache.getIfPresent(normalized);
        return count != null && count >= maxAttempts;
    }

    public void registrarFallo(String key) {
        String normalized = normalizeKey(key);
        if (normalized.isEmpty()) {
            return;
        }
        synchronized (attemptsCache) {
            Integer current = attemptsCache.getIfPresent(normalized);
            int next = (current == null ? 0 : current) + 1;
            attemptsCache.put(normalized, next);
        }
    }

    public void limpiarIntentos(String key) {
        String normalized = normalizeKey(key);
        if (!normalized.isEmpty()) {
            attemptsCache.invalidate(normalized);
        }
    }

    public int obtenerIntentos(String key) {
        String normalized = normalizeKey(key);
        if (normalized.isEmpty()) {
            return 0;
        }
        Integer count = attemptsCache.getIfPresent(normalized);
        return count != null ? count : 0;
    }

    private String normalizeKey(String key) {
        return StringUtils.trimToEmpty(key).toLowerCase();
    }
}
