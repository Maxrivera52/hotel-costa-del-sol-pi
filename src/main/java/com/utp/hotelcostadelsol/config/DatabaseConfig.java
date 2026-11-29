package com.utp.hotelcostadelsol.config;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.DataAccessException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * Gestor centralizado del pool de conexiones HikariCP sobre PostgreSQL.
 * Soporta variables de entorno en la nube (Railway: DATABASE_URL, PGHOST/PGUSER/PGPASSWORD,
 * DB_URL) y, en su defecto, la configuracion local de config/db.properties.
 * Si PostgreSQL no responde no existe modo alterno: las operaciones fallan con
 * {@link SQLException} / {@link DataAccessException} y se reintenta la conexion periodicamente.
 * Integra registro estructurado con Logback (SLF4J), validaciones con Google Guava
 * y saneamiento de parametros con Apache Commons Lang3.
 */
public final class DatabaseConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseConfig.class);
    private static final String DEFAULT_DRIVER = "org.postgresql.Driver";
    private static final String DEFAULT_PG_PORT = "5432";
    private static final String DEFAULT_PG_DATABASE = "railway";
    private static final int DEFAULT_MAX_POOL_SIZE = 10;
    private static final int DEFAULT_MIN_IDLE = 2;
    private static final long DEFAULT_CONNECTION_TIMEOUT_MS = 15000L;
    private static final long DEFAULT_ENV_INIT_FAIL_TIMEOUT_MS = 5000L;
    private static final long DEFAULT_LOCAL_INIT_FAIL_TIMEOUT_MS = 1200L;
    /** Espera minima entre intentos de reconexion cuando el pool no pudo iniciarse. */
    private static final long ESPERA_REINTENTO_MS = 10_000L;

    private static volatile HikariDataSource dataSource;
    private static long proximoReintentoMs = 0L;
    private static final ThreadLocal<Connection> TX_CONNECTION = new ThreadLocal<>();

    record DbConnectionSettings(
            String driver,
            String jdbcUrl,
            String username,
            String password,
            int maximumPoolSize,
            int minimumIdle,
            long connectionTimeoutMs,
            long initializationFailTimeoutMs,
            boolean fromEnvironment
    ) {}

    static {
        initDataSource();
    }

    private DatabaseConfig() {
        // Clase utilitaria no instanciable
    }

    private static synchronized void initDataSource() {
        DbConnectionSettings settings = null;
        try (InputStream input = DatabaseConfig.class.getClassLoader().getResourceAsStream("config/db.properties")) {
            Properties prop = new Properties();
            if (input != null) {
                prop.load(input);
            }

            settings = resolveConnectionSettings(System.getenv(), prop);
            if (StringUtils.isBlank(settings.jdbcUrl())) {
                LOGGER.error("No se configuro la URL JDBC de PostgreSQL: la aplicacion no podra operar hasta definirla.");
                return;
            }

            Preconditions.checkArgument(StringUtils.isNotBlank(settings.driver()), "El driver JDBC no puede estar vacio");

            HikariConfig config = new HikariConfig();
            config.setDriverClassName(settings.driver());
            config.setJdbcUrl(settings.jdbcUrl());
            if (StringUtils.isNotBlank(settings.username())) {
                config.setUsername(settings.username());
            }
            if (settings.password() != null) {
                config.setPassword(settings.password());
            }

            config.setMaximumPoolSize(settings.maximumPoolSize());
            config.setMinimumIdle(settings.minimumIdle());
            config.setConnectionTimeout(settings.connectionTimeoutMs());
            config.setInitializationFailTimeout(settings.initializationFailTimeoutMs());

            HikariDataSource nuevoPool = new HikariDataSource(config);
            try (Connection conn = nuevoPool.getConnection()) {
                String sourceLabel = settings.fromEnvironment() ? "variables de entorno" : "config/db.properties";
                LOGGER.info("Conectado exitosamente al pool PostgreSQL/HikariCP ({}) en {}", sourceLabel, settings.jdbcUrl());
            } catch (SQLException ex) {
                nuevoPool.close();
                throw ex;
            }
            dataSource = nuevoPool;
        } catch (Exception ex) {
            String sourceLabel = (settings != null && settings.fromEnvironment())
                    ? "variables de entorno"
                    : "config/db.properties";
            LOGGER.error("PostgreSQL no accesible desde {} ({}). Las operaciones fallaran hasta restablecer la conexion.",
                    sourceLabel, ex.getMessage());
            dataSource = null;
            // Las peticiones inmediatas fallan de inmediato en lugar de repetir la espera de conexion
            proximoReintentoMs = System.currentTimeMillis() + ESPERA_REINTENTO_MS;
        }
    }

    /**
     * Si el pool no llego a iniciarse (PostgreSQL caido al arrancar), vuelve a intentarlo
     * como maximo una vez cada {@link #ESPERA_REINTENTO_MS} para no demorar cada peticion.
     */
    private static synchronized void reconectarSiCorresponde() {
        if (dataSource != null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        if (ahora < proximoReintentoMs) {
            return;
        }
        proximoReintentoMs = ahora + ESPERA_REINTENTO_MS;
        initDataSource();
    }

    private static Connection obtenerConexionDelPool() throws SQLException {
        if (dataSource == null) {
            reconectarSiCorresponde();
        }
        HikariDataSource pool = dataSource;
        if (pool == null) {
            throw new SQLException("La base de datos PostgreSQL no se encuentra disponible.");
        }
        return pool.getConnection();
    }

    static DbConnectionSettings resolveConnectionSettings(Map<String, String> env, Properties prop) {
        Map<String, String> safeEnv = env != null ? env : Map.of();
        Properties safeProp = prop != null ? prop : new Properties();

        String driver = firstNonBlank(safeEnv.get("DB_DRIVER"), safeProp.getProperty("db.driver"), DEFAULT_DRIVER);
        String jdbcUrl = null;
        String username = null;
        String password = null;
        boolean fromEnvironment = false;

        String envDbUrl = StringUtils.trimToNull(safeEnv.get("DB_URL"));
        String envDatabaseUrl = StringUtils.trimToNull(safeEnv.get("DATABASE_URL"));
        String envPgHost = StringUtils.trimToNull(safeEnv.get("PGHOST"));

        if (envDbUrl != null) {
            fromEnvironment = true;
            if (isPostgresUri(envDbUrl)) {
                ParsedPostgresUri parsed = parsePostgresUri(envDbUrl);
                jdbcUrl = parsed.jdbcUrl();
                username = firstNonBlank(safeEnv.get("DB_USER"), parsed.username(), safeProp.getProperty("db.user"), "");
                password = firstNonNull(
                        StringUtils.trimToNull(safeEnv.get("DB_PASSWORD")),
                        parsed.password(),
                        safeProp.getProperty("db.password")
                );
            } else {
                jdbcUrl = envDbUrl;
                username = firstNonBlank(safeEnv.get("DB_USER"), safeProp.getProperty("db.user"), "");
                password = firstNonNull(
                        StringUtils.trimToNull(safeEnv.get("DB_PASSWORD")),
                        safeProp.getProperty("db.password")
                );
            }
        } else if (envDatabaseUrl != null) {
            fromEnvironment = true;
            if (isPostgresUri(envDatabaseUrl)) {
                ParsedPostgresUri parsed = parsePostgresUri(envDatabaseUrl);
                jdbcUrl = parsed.jdbcUrl();
                username = firstNonBlank(safeEnv.get("DB_USER"), parsed.username(), "");
                password = firstNonNull(StringUtils.trimToNull(safeEnv.get("DB_PASSWORD")), parsed.password());
            } else {
                jdbcUrl = envDatabaseUrl;
                username = firstNonBlank(safeEnv.get("DB_USER"), safeProp.getProperty("db.user"), "");
                password = firstNonNull(
                        StringUtils.trimToNull(safeEnv.get("DB_PASSWORD")),
                        safeProp.getProperty("db.password")
                );
            }
        } else if (envPgHost != null) {
            fromEnvironment = true;
            String pgPort = firstNonBlank(safeEnv.get("PGPORT"), DEFAULT_PG_PORT);
            String pgDatabase = firstNonBlank(safeEnv.get("PGDATABASE"), DEFAULT_PG_DATABASE);
            String pgSslMode = StringUtils.trimToNull(safeEnv.get("PGSSLMODE"));

            StringBuilder urlBuilder = new StringBuilder("jdbc:postgresql://")
                    .append(envPgHost)
                    .append(":")
                    .append(pgPort)
                    .append("/")
                    .append(pgDatabase);
            if (pgSslMode != null) {
                urlBuilder.append("?sslmode=").append(pgSslMode);
            }
            jdbcUrl = urlBuilder.toString();
            username = firstNonBlank(safeEnv.get("PGUSER"), safeEnv.get("DB_USER"), "");
            password = firstNonNull(safeEnv.get("PGPASSWORD"), safeEnv.get("DB_PASSWORD"));
        } else {
            jdbcUrl = StringUtils.trimToNull(safeProp.getProperty("db.url"));
            username = StringUtils.trimToEmpty(safeProp.getProperty("db.user"));
            password = safeProp.getProperty("db.password");
        }

        int maximumPoolSize = parseIntSetting(
                safeEnv.get("DB_POOL_MAX_SIZE"),
                safeProp.getProperty("db.pool.maximumPoolSize"),
                DEFAULT_MAX_POOL_SIZE
        );
        int minimumIdle = parseIntSetting(
                safeEnv.get("DB_POOL_MIN_IDLE"),
                safeProp.getProperty("db.pool.minimumIdle"),
                DEFAULT_MIN_IDLE
        );
        long connectionTimeoutMs = parseLongSetting(
                safeEnv.get("DB_CONNECTION_TIMEOUT"),
                safeProp.getProperty("db.pool.connectionTimeout"),
                DEFAULT_CONNECTION_TIMEOUT_MS
        );
        long defaultInitFailTimeout = fromEnvironment ? DEFAULT_ENV_INIT_FAIL_TIMEOUT_MS : DEFAULT_LOCAL_INIT_FAIL_TIMEOUT_MS;
        long initializationFailTimeoutMs = parseLongSetting(
                safeEnv.get("DB_INIT_FAIL_TIMEOUT"),
                safeProp.getProperty("db.pool.initializationFailTimeout"),
                defaultInitFailTimeout
        );

        return new DbConnectionSettings(
                driver,
                jdbcUrl,
                username,
                password,
                maximumPoolSize,
                minimumIdle,
                connectionTimeoutMs,
                initializationFailTimeoutMs,
                fromEnvironment
        );
    }

    private static boolean isPostgresUri(String value) {
        String lower = value.toLowerCase();
        return lower.startsWith("postgres://") || lower.startsWith("postgresql://");
    }

    private record ParsedPostgresUri(String jdbcUrl, String username, String password) {}

    private static ParsedPostgresUri parsePostgresUri(String rawUri) {
        URI uri = URI.create(rawUri);
        String host = uri.getHost();
        Preconditions.checkArgument(StringUtils.isNotBlank(host), "URI de PostgreSQL sin host valido");

        int port = uri.getPort() > 0 ? uri.getPort() : Integer.parseInt(DEFAULT_PG_PORT);
        String rawPath = StringUtils.defaultString(uri.getPath());
        String database = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
        Preconditions.checkArgument(StringUtils.isNotBlank(database), "URI de PostgreSQL sin base de datos");

        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                .append(host)
                .append(":")
                .append(port)
                .append("/")
                .append(database);
        if (StringUtils.isNotBlank(uri.getRawQuery())) {
            jdbc.append("?").append(uri.getRawQuery());
        }

        String user = null;
        String pass = null;
        String rawUserInfo = uri.getRawUserInfo();
        if (StringUtils.isNotBlank(rawUserInfo)) {
            int colonIdx = rawUserInfo.indexOf(':');
            if (colonIdx >= 0) {
                user = decodeUrlPart(rawUserInfo.substring(0, colonIdx));
                pass = decodeUrlPart(rawUserInfo.substring(colonIdx + 1));
            } else {
                user = decodeUrlPart(rawUserInfo);
            }
        }
        return new ParsedPostgresUri(jdbc.toString(), user, pass);
    }

    private static String decodeUrlPart(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (StringUtils.isNotBlank(candidate)) {
                return candidate.trim();
            }
        }
        return "";
    }

    private static String firstNonNull(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    private static int parseIntSetting(String envValue, String propValue, int defaultValue) {
        String raw = firstNonBlank(envValue, propValue);
        if (StringUtils.isBlank(raw)) {
            return defaultValue;
        }
        return Integer.parseInt(raw);
    }

    private static long parseLongSetting(String envValue, String propValue, long defaultValue) {
        String raw = firstNonBlank(envValue, propValue);
        if (StringUtils.isBlank(raw)) {
            return defaultValue;
        }
        return Long.parseLong(raw);
    }

    /**
     * Ejecuta una operacion de negocio dentro de una transaccion JDBC atomica.
     * Si la base de datos no esta disponible lanza {@link DataAccessException} sin ejecutar la accion.
     *
     * @param action bloque de logica transaccional
     * @param <T>    tipo de retorno
     * @return resultado de la accion
     */
    public static <T> T executeInTransaction(Supplier<T> action) {
        Preconditions.checkNotNull(action, "La accion transaccional no puede ser nula");
        if (TX_CONNECTION.get() != null) {
            // Reutiliza la transaccion activa en llamadas anidadas
            return action.get();
        }

        Connection realConn = null;
        boolean originalAutoCommit = true;
        try {
            realConn = obtenerConexionDelPool();
            originalAutoCommit = realConn.getAutoCommit();
            realConn.setAutoCommit(false);
            TX_CONNECTION.set(realConn);

            T result = action.get();
            realConn.commit();
            return result;
        } catch (RuntimeException | Error ex) {
            rollbackQuietly(realConn);
            throw ex;
        } catch (SQLException ex) {
            rollbackQuietly(realConn);
            throw new DataAccessException("Error en transaccion de base de datos", ex);
        } finally {
            TX_CONNECTION.remove();
            if (realConn != null) {
                try {
                    realConn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Ignorar al restaurar antes de devolver al pool
                }
                try {
                    realConn.close();
                } catch (SQLException ignored) {
                    // Ignorar al cerrar conexion del pool
                }
            }
        }
    }

    private static void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException rollbackEx) {
                LOGGER.warn("No se pudo ejecutar rollback transaccional: {}", rollbackEx.getMessage());
            }
        }
    }

    private static Connection wrapTransactionConnection(Connection realConn) {
        return (Connection) Proxy.newProxyInstance(
                DatabaseConfig.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("close".equals(name)) {
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return false;
                    }
                    try {
                        return method.invoke(realConn, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                }
        );
    }

    /**
     * Obtiene una conexion activa del pool HikariCP, o la conexion transaccional vigente.
     *
     * @return Conexion JDBC a PostgreSQL
     * @throws SQLException si el motor PostgreSQL no se encuentra activo
     */
    public static Connection getConnection() throws SQLException {
        Connection txConn = TX_CONNECTION.get();
        if (txConn != null) {
            return wrapTransactionConnection(txConn);
        }
        return obtenerConexionDelPool();
    }

    /**
     * Cierra de forma segura el pool de conexiones al detener el contenedor web.
     */
    public static void shutdown() {
        HikariDataSource pool = dataSource;
        if (pool != null && !pool.isClosed()) {
            LOGGER.info("Cerrando pool de conexiones HikariCP...");
            pool.close();
        }
    }
}
