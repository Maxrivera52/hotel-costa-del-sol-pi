package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * Validaciones compartidas de formato para correo electronico, telefono, documentos de identidad
 * y fechas ISO (AAAA-MM-DD) utilizadas por los servicios y Managed Beans.
 */
public final class ValidadorCampos {

    public static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    public static final Pattern TELEFONO_PATTERN =
            Pattern.compile("^[+]?[0-9()\\s-]{7,20}$");
    public static final Pattern DNI_PATTERN = Pattern.compile("^\\d{8}$");
    public static final Pattern CE_PATTERN = Pattern.compile("^[A-Za-z0-9]{9,12}$");
    public static final Pattern PASAPORTE_PATTERN = Pattern.compile("^[A-Za-z0-9]{6,15}$");

    private ValidadorCampos() {
        // Clase utilitaria no instanciable
    }

    /**
     * Comprueba si el correo tiene un formato valido (usuario@dominio.tld).
     */
    public static boolean esCorreoValido(String email) {
        if (StringUtils.isBlank(email)) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Comprueba si el telefono contiene solo caracteres permitidos y entre 7 y 15 digitos reales.
     */
    public static boolean esTelefonoValido(String telefono) {
        if (StringUtils.isBlank(telefono)) {
            return false;
        }
        String limpio = telefono.trim();
        if (!TELEFONO_PATTERN.matcher(limpio).matches()) {
            return false;
        }
        int digitos = 0;
        for (int i = 0; i < limpio.length(); i++) {
            if (Character.isDigit(limpio.charAt(i))) {
                digitos++;
            }
        }
        return digitos >= 7 && digitos <= 15;
    }

    /**
     * Valida el numero de documento segun el tipo declarado (DNI, CE o PASAPORTE).
     */
    public static void validarDocumento(String tipo, String numero) {
        String numLimpio = StringUtils.trimToEmpty(numero);
        Preconditions.checkArgument(StringUtils.isNotBlank(numLimpio),
                "El numero de documento es obligatorio.");
        String tipoNorm = StringUtils.defaultIfBlank(StringUtils.trimToEmpty(tipo), "DNI").toUpperCase();
        switch (tipoNorm) {
            case "DNI" -> Preconditions.checkArgument(DNI_PATTERN.matcher(numLimpio).matches(),
                    "El DNI debe tener exactamente 8 dígitos numéricos.");
            case "CE" -> Preconditions.checkArgument(CE_PATTERN.matcher(numLimpio).matches(),
                    "El Carné de Extranjería debe tener entre 9 y 12 caracteres alfanuméricos.");
            case "PASAPORTE" -> Preconditions.checkArgument(PASAPORTE_PATTERN.matcher(numLimpio).matches(),
                    "El Pasaporte debe tener entre 6 y 15 caracteres alfanuméricos.");
            default -> throw new IllegalArgumentException("Tipo de documento no válido: " + tipoNorm);
        }
    }

    /**
     * Convierte una cadena ISO (AAAA-MM-DD) a LocalDate lanzando un mensaje claro en caso de error.
     */
    public static LocalDate parsearFechaIso(String valor, String etiquetaCampo) {
        String etiqueta = StringUtils.defaultIfBlank(etiquetaCampo, "fecha");
        String limpio = StringUtils.trimToEmpty(valor);
        Preconditions.checkArgument(StringUtils.isNotBlank(limpio),
                "La " + etiqueta + " es obligatoria.");
        try {
            return LocalDate.parse(limpio);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(
                    "La " + etiqueta + " debe tener un formato de fecha válido (AAAA-MM-DD).");
        }
    }

    /**
     * Convierte una cadena ISO (AAAA-MM-DD) opcional a LocalDate; retorna null si esta en blanco.
     */
    public static LocalDate parsearFechaIsoOpcional(String valor, String etiquetaCampo) {
        if (StringUtils.isBlank(valor)) {
            return null;
        }
        return parsearFechaIso(valor, etiquetaCampo);
    }
}
