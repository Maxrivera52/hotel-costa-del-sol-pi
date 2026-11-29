package com.utp.hotelcostadelsol.config;

import com.utp.hotelcostadelsol.dao.DataAccessException;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.PartialViewContext;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;

/**
 * Punto unico de la capa web para informar errores al usuario.
 * <ul>
 *   <li>Falla de base de datos: se registra con su traza y se marca la peticion para que la plantilla
 *       abra la ventana modal "Algo salió mal". El detalle tecnico nunca llega a la pantalla.</li>
 *   <li>Error de negocio o de validacion: se muestra como mensaje con el texto de la excepcion.</li>
 * </ul>
 */
public final class ErrorSistema {

    private static final Logger LOGGER = LoggerFactory.getLogger(ErrorSistema.class);

    /** Atributo de peticion que la plantilla layout.xhtml consulta para abrir la ventana modal. */
    public static final String ATRIBUTO_PETICION = "errorSistema";
    /** Contenedor de layout.xhtml que aloja la ventana modal; se redibuja cuando la falla ocurre en una accion ajax. */
    public static final String ID_AVISO = "avisoErrorSistema";
    /** Vista a la que se redirige cuando la falla no pudo mostrarse sobre la pagina actual. */
    public static final String VISTA_ERROR = "/error.xhtml";

    private static final String MENSAJE_GENERICO = "Ocurrió un error inesperado. Inténtelo nuevamente.";

    private ErrorSistema() {
        // Clase utilitaria no instanciable
    }

    /** Indica si la excepcion, o alguna de sus causas, es una falla de acceso a la base de datos. */
    public static boolean esFallaDeDatos(Throwable error) {
        Throwable actual = error;
        while (actual != null) {
            if (actual instanceof DataAccessException) {
                return true;
            }
            actual = actual.getCause() == actual ? null : actual.getCause();
        }
        return false;
    }

    /**
     * Informa al usuario un error ocurrido en una accion: ventana modal si es una falla de datos,
     * mensaje con el texto de la excepcion en cualquier otro caso.
     */
    public static void notificar(String titulo, Throwable error) {
        notificar(FacesContext.getCurrentInstance(), titulo, error);
    }

    static void notificar(FacesContext fc, String titulo, Throwable error) {
        if (esFallaDeDatos(error)) {
            registrarFalla(fc, error);
            return;
        }
        if (fc != null) {
            String detalle = error != null ? StringUtils.defaultIfBlank(error.getMessage(), MENSAJE_GENERICO) : MENSAJE_GENERICO;
            fc.addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, titulo, detalle));
        }
    }

    /**
     * Ejecuta la carga de datos de una vista. Si la base de datos falla abre la ventana modal y permite
     * que la pagina termine de mostrarse (sin esos datos); cualquier otro error se propaga.
     *
     * @return true si la carga termino correctamente
     */
    public static boolean cargar(Runnable carga) {
        return cargar(FacesContext.getCurrentInstance(), carga);
    }

    static boolean cargar(FacesContext fc, Runnable carga) {
        try {
            carga.run();
            return true;
        } catch (RuntimeException e) {
            if (!esFallaDeDatos(e)) {
                throw e;
            }
            registrarFalla(fc, e);
            return false;
        }
    }

    private static void registrarFalla(FacesContext fc, Throwable error) {
        LOGGER.error("Falla de acceso a datos atendiendo la peticion: {}", error.getMessage(), error);
        marcarPeticion(fc);
    }

    /**
     * Marca la peticion para que la plantilla abra la ventana modal. Una accion ajax solo redibuja los
     * componentes que pidio, asi que ademas se le agrega el contenedor del aviso.
     */
    static void marcarPeticion(FacesContext fc) {
        if (fc == null || fc.getExternalContext() == null) {
            return;
        }
        fc.getExternalContext().getRequestMap().put(ATRIBUTO_PETICION, Boolean.TRUE);

        PartialViewContext parcial = fc.getPartialViewContext();
        if (parcial != null && parcial.isAjaxRequest()) {
            Collection<String> idsARedibujar = parcial.getRenderIds();
            if (idsARedibujar != null && !idsARedibujar.contains(ID_AVISO)) {
                idsARedibujar.add(ID_AVISO);
            }
        }
    }
}
