package com.utp.hotelcostadelsol.config;

import com.google.common.collect.ImmutableList;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Configuracion centralizada de paginacion y limites de visualizacion en UI.
 * Carga los valores desde {@code config/ui.properties} con respaldos seguros.
 */
public final class PaginacionConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaginacionConfig.class);
    private static final String CONFIG_PATH = "config/ui.properties";

    private static final int FALLBACK_DEFAULT_PAGE_SIZE = 10;
    private static final int FALLBACK_COMPACT_PAGE_SIZE = 5;
    private static final int FALLBACK_MAX_VISIBLE_PAGES = 5;
    private static final int FALLBACK_MAX_AUDITORIA_RECIENTE = 200;
    private static final List<Integer> FALLBACK_PAGE_SIZE_OPTIONS = ImmutableList.of(5, 10, 20, 50);

    private static final int DEFAULT_PAGE_SIZE;
    private static final int COMPACT_PAGE_SIZE;
    private static final int MAX_VISIBLE_PAGES;
    private static final int MAX_AUDITORIA_RECIENTE;
    private static final List<Integer> PAGE_SIZE_OPTIONS;

    static {
        Properties prop = new Properties();
        try (InputStream input = PaginacionConfig.class.getClassLoader().getResourceAsStream(CONFIG_PATH)) {
            if (input != null) {
                prop.load(input);
            } else {
                LOGGER.warn("No se encontro {} en el classpath; usando valores de respaldo para paginacion.", CONFIG_PATH);
            }
        } catch (Exception e) {
            LOGGER.warn("No se pudo leer {}; usando valores de respaldo: {}", CONFIG_PATH, e.getMessage());
        }

        DEFAULT_PAGE_SIZE = parsePositiveInt(prop.getProperty("ui.pagination.defaultPageSize"), FALLBACK_DEFAULT_PAGE_SIZE);
        COMPACT_PAGE_SIZE = parsePositiveInt(prop.getProperty("ui.pagination.compactPageSize"), FALLBACK_COMPACT_PAGE_SIZE);
        MAX_VISIBLE_PAGES = parsePositiveInt(prop.getProperty("ui.pagination.maxVisiblePages"), FALLBACK_MAX_VISIBLE_PAGES);
        MAX_AUDITORIA_RECIENTE = parsePositiveInt(prop.getProperty("ui.audit.maxRecentRows"), FALLBACK_MAX_AUDITORIA_RECIENTE);
        PAGE_SIZE_OPTIONS = parsePageSizeOptions(prop.getProperty("ui.pagination.pageSizeOptions"));
    }

    private PaginacionConfig() {
        // Clase utilitaria no instanciable
    }

    public static int getDefaultPageSize() {
        return DEFAULT_PAGE_SIZE;
    }

    public static int getCompactPageSize() {
        return COMPACT_PAGE_SIZE;
    }

    public static List<Integer> getPageSizeOptions() {
        return PAGE_SIZE_OPTIONS;
    }

    public static int getMaxVisiblePages() {
        return MAX_VISIBLE_PAGES;
    }

    public static int getMaxAuditoriaReciente() {
        return MAX_AUDITORIA_RECIENTE;
    }

    private static int parsePositiveInt(String raw, int fallback) {
        if (StringUtils.isBlank(raw)) {
            return fallback;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? val : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static List<Integer> parsePageSizeOptions(String raw) {
        if (StringUtils.isBlank(raw)) {
            return FALLBACK_PAGE_SIZE_OPTIONS;
        }
        List<Integer> opciones = new ArrayList<>();
        for (String token : raw.split(",")) {
            int parsed = parsePositiveInt(token, -1);
            if (parsed > 0 && !opciones.contains(parsed)) {
                opciones.add(parsed);
            }
        }
        return opciones.isEmpty() ? FALLBACK_PAGE_SIZE_OPTIONS : ImmutableList.copyOf(opciones);
    }
}
