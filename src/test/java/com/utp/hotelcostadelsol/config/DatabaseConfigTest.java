package com.utp.hotelcostadelsol.config;

import com.utp.hotelcostadelsol.config.DatabaseConfig.DbConnectionSettings;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {

    @Test
    void resolveConnectionSettingsParsesRailwayDatabaseUrl() {
        Map<String, String> env = Map.of(
                "DATABASE_URL",
                "postgresql://postgres:p%40ss%3A123@postgres.railway.internal:5432/railway?sslmode=require"
        );

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(env, new Properties());

        assertTrue(settings.fromEnvironment());
        assertEquals("org.postgresql.Driver", settings.driver());
        assertEquals("jdbc:postgresql://postgres.railway.internal:5432/railway?sslmode=require", settings.jdbcUrl());
        assertEquals("postgres", settings.username());
        assertEquals("p@ss:123", settings.password());
        assertEquals(5000L, settings.initializationFailTimeoutMs());
    }

    @Test
    void resolveConnectionSettingsParsesLegacyPostgresSchemeWithDefaultPort() {
        Map<String, String> env = Map.of(
                "DATABASE_URL",
                "postgres://hotel_user:secret@db.internal/hotel_costa_sol_pi"
        );

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(env, new Properties());

        assertTrue(settings.fromEnvironment());
        assertEquals("jdbc:postgresql://db.internal:5432/hotel_costa_sol_pi", settings.jdbcUrl());
        assertEquals("hotel_user", settings.username());
        assertEquals("secret", settings.password());
    }

    @Test
    void resolveConnectionSettingsSupportsSplitPgEnvironmentVariables() {
        Map<String, String> env = Map.of(
                "PGHOST", "roundhouse.proxy.rlwy.net",
                "PGPORT", "43210",
                "PGDATABASE", "railway",
                "PGUSER", "postgres",
                "PGPASSWORD", "pg-secret",
                "PGSSLMODE", "require"
        );

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(env, new Properties());

        assertTrue(settings.fromEnvironment());
        assertEquals("jdbc:postgresql://roundhouse.proxy.rlwy.net:43210/railway?sslmode=require", settings.jdbcUrl());
        assertEquals("postgres", settings.username());
        assertEquals("pg-secret", settings.password());
    }

    @Test
    void resolveConnectionSettingsPrioritizesExplicitDbUrlOverDatabaseUrlAndPgHost() {
        Map<String, String> env = Map.of(
                "DB_URL", "jdbc:postgresql://custom-host:5433/hotel_db",
                "DB_USER", "custom_user",
                "DB_PASSWORD", "custom_pass",
                "DATABASE_URL", "postgresql://other:other@ignored:5432/ignored",
                "PGHOST", "ignored-host"
        );

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(env, new Properties());

        assertTrue(settings.fromEnvironment());
        assertEquals("jdbc:postgresql://custom-host:5433/hotel_db", settings.jdbcUrl());
        assertEquals("custom_user", settings.username());
        assertEquals("custom_pass", settings.password());
    }

    @Test
    void resolveConnectionSettingsFallsBackToPropertiesWhenEnvIsEmpty() {
        Properties props = new Properties();
        props.setProperty("db.driver", "org.postgresql.Driver");
        props.setProperty("db.url", "jdbc:postgresql://localhost:5432/hotel_costa_sol_pi");
        props.setProperty("db.user", "postgres");
        props.setProperty("db.password", "local-pass");
        props.setProperty("db.pool.maximumPoolSize", "8");
        props.setProperty("db.pool.minimumIdle", "1");
        props.setProperty("db.pool.connectionTimeout", "10000");

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(Map.of(), props);

        assertFalse(settings.fromEnvironment());
        assertEquals("jdbc:postgresql://localhost:5432/hotel_costa_sol_pi", settings.jdbcUrl());
        assertEquals("postgres", settings.username());
        assertEquals("local-pass", settings.password());
        assertEquals(8, settings.maximumPoolSize());
        assertEquals(1, settings.minimumIdle());
        assertEquals(10000L, settings.connectionTimeoutMs());
        assertEquals(1200L, settings.initializationFailTimeoutMs());
    }

    @Test
    void resolveConnectionSettingsAppliesCustomPoolTuningFromEnv() {
        Map<String, String> env = Map.of(
                "DATABASE_URL", "postgresql://u:p@db:5432/app",
                "DB_POOL_MAX_SIZE", "20",
                "DB_POOL_MIN_IDLE", "4",
                "DB_CONNECTION_TIMEOUT", "25000",
                "DB_INIT_FAIL_TIMEOUT", "9000"
        );

        DbConnectionSettings settings = DatabaseConfig.resolveConnectionSettings(env, new Properties());

        assertEquals(20, settings.maximumPoolSize());
        assertEquals(4, settings.minimumIdle());
        assertEquals(25000L, settings.connectionTimeoutMs());
        assertEquals(9000L, settings.initializationFailTimeoutMs());
    }
}
