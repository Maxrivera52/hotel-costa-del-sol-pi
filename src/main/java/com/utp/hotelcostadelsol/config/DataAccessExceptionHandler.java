package com.utp.hotelcostadelsol.config;

import jakarta.faces.FacesException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerWrapper;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import jakarta.faces.event.PhaseId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Iterator;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Red de seguridad para fallas de base de datos que ningun bean atrapo, en lugar de la traza del
 * contenedor. Si ocurren al procesar una accion, el usuario permanece en su pagina y se abre la ventana
 * modal "Algo salió mal"; si ocurren mientras la pagina ya se dibujaba, se redirige a
 * {@link ErrorSistema#VISTA_ERROR}, que muestra el mismo aviso.
 */
public class DataAccessExceptionHandler extends ExceptionHandlerWrapper {

    private static final Logger LOGGER = LoggerFactory.getLogger(DataAccessExceptionHandler.class);

    private final Supplier<FacesContext> facesContextSupplier;

    public DataAccessExceptionHandler(ExceptionHandler wrapped) {
        this(wrapped, FacesContext::getCurrentInstance);
    }

    DataAccessExceptionHandler(ExceptionHandler wrapped, Supplier<FacesContext> facesContextSupplier) {
        super(wrapped);
        this.facesContextSupplier = Objects.requireNonNull(facesContextSupplier, "facesContextSupplier");
    }

    @Override
    public void handle() throws FacesException {
        Iterator<ExceptionQueuedEvent> iterator = getUnhandledExceptionQueuedEvents().iterator();
        while (iterator.hasNext()) {
            Throwable exception = iterator.next().getContext().getException();
            if (!ErrorSistema.esFallaDeDatos(exception)) {
                continue;
            }

            iterator.remove();
            LOGGER.error("Falla de acceso a datos no controlada por la vista: {}", exception.getMessage(), exception);

            FacesContext fc = facesContextSupplier.get();
            if (fc == null || fc.getResponseComplete()) {
                continue;
            }
            ExternalContext ec = fc.getExternalContext();
            if (fc.getCurrentPhaseId() != PhaseId.RENDER_RESPONSE) {
                // La falla ocurrio al procesar una accion: la pagina aun no se dibuja, asi que el usuario
                // permanece en ella y la plantilla abre la ventana modal.
                ec.getRequestMap().put(ErrorSistema.ATRIBUTO_PETICION, Boolean.TRUE);
                continue;
            }
            if (ec.isResponseCommitted()) {
                LOGGER.warn("La respuesta ya habia comenzado a enviarse; no es posible redirigir a {}.", ErrorSistema.VISTA_ERROR);
                continue;
            }
            String contextPath = ec.getRequestContextPath();
            String targetUrl = (contextPath != null ? contextPath : "") + ErrorSistema.VISTA_ERROR;
            try {
                ec.redirect(targetUrl);
                fc.responseComplete();
            } catch (IOException ioEx) {
                throw new FacesException("Error redirigiendo a la pagina de error del sistema.", ioEx);
            }
        }

        getWrapped().handle();
    }
}
