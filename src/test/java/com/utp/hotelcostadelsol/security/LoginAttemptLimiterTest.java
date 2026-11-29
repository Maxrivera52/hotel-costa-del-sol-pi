package com.utp.hotelcostadelsol.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias para LoginAttemptLimiter (bloqueo temporal por intentos fallidos).
 */
class LoginAttemptLimiterTest {

    @Test
    @DisplayName("Debe bloquear al alcanzar 5 intentos fallidos y limpiar al autenticar")
    void shouldLockAfterFiveFailedAttemptsAndResetOnSuccess() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(5, 15);
        String key = "Cliente@Correo.com";

        for (int i = 0; i < 4; i++) {
            limiter.registrarFallo(key);
            assertFalse(limiter.estaBloqueado(key));
        }

        limiter.registrarFallo("  cliente@correo.com  ");
        assertEquals(5, limiter.obtenerIntentos(key));
        assertTrue(limiter.estaBloqueado(key));

        limiter.limpiarIntentos(key);
        assertFalse(limiter.estaBloqueado(key));
        assertEquals(0, limiter.obtenerIntentos(key));
    }

    @Test
    @DisplayName("Debe aislar el conteo de intentos por identificador")
    void shouldIsolateAttemptsByIdentifier() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(3, 15);
        limiter.registrarFallo("userA");
        limiter.registrarFallo("userA");
        limiter.registrarFallo("userA");

        assertTrue(limiter.estaBloqueado("userA"));
        assertFalse(limiter.estaBloqueado("userB"));
        assertEquals(0, limiter.obtenerIntentos("userB"));
    }
}
