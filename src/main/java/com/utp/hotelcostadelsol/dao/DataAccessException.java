package com.utp.hotelcostadelsol.dao;

/**
 * Falla de acceso a la base de datos (conexion caida, consulta invalida, restriccion violada).
 * Los DAO la lanzan en lugar de devolver datos de respaldo, de modo que la capa web pueda
 * avisar al usuario que algo salio mal en vez de mostrar informacion que no es real.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Texto apto para mostrar al usuario final; el detalle tecnico viaja en la causa. */
    public static final String MENSAJE_USUARIO =
            "No pudimos completar la operación por un problema con la base de datos. Inténtelo nuevamente en unos minutos.";

    public DataAccessException(String detalleTecnico, Throwable causa) {
        super(detalleTecnico, causa);
    }
}
