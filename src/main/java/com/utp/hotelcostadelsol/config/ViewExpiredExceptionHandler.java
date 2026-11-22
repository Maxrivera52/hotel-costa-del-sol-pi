package com.utp.hotelcostadelsol.config;

import jakarta.faces.FacesException;
import jakarta.faces.application.ViewExpiredException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerWrapper;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Iterator;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Manejador global de excepciones JSF que intercepta {@link ViewExpiredException}
 * (por sesion expirada, reinicio del contenedor o multiples pestanas) y redirige
 * de forma limpia a la pantalla de inicio de sesion.
 */
public class ViewExpiredExceptionHandler extends ExceptionHandlerWrapper {

    private static final Logger LOGGER = LoggerFactory.getLogger(ViewExpiredExceptionHandler.class);
    private static final String EXPIRED_LOGIN_PATH = "/login.xhtml?expired=true";

    private final Supplier<FacesContext> facesContextSupplier;

    public ViewExpiredExceptionHandler(ExceptionHandler wrapped) {
        this(wrapped, FacesContext::getCurrentInstance);
    }

    ViewExpiredExceptionHandler(ExceptionHandler wrapped, Supplier<FacesContext> facesContextSupplier) {
        super(wrapped);
        this.facesContextSupplier = Objects.requireNonNull(facesContextSupplier, "facesContextSupplier");
    }

    @Override
    public void handle() throws FacesException {
        Iterator<ExceptionQueuedEvent> iterator = getUnhandledExceptionQueuedEvents().iterator();
        while (iterator.hasNext()) {
            ExceptionQueuedEvent event = iterator.next();
            Throwable exception = event.getContext().getException();
            ViewExpiredException viewExpired = findViewExpiredException(exception);
            if (viewExpired == null) {
                continue;
            }

            iterator.remove();
            LOGGER.warn("Vista JSF expirada para viewId '{}'. Redirigiendo a {}.",
                    viewExpired.getViewId(), EXPIRED_LOGIN_PATH);

            FacesContext fc = facesContextSupplier.get();
            if (fc != null && !fc.getResponseComplete()) {
                String contextPath = fc.getExternalContext().getRequestContextPath();
                String targetUrl = (contextPath != null ? contextPath : "") + EXPIRED_LOGIN_PATH;
                try {
                    fc.getExternalContext().redirect(targetUrl);
                    fc.responseComplete();
                } catch (IOException ioEx) {
                    LOGGER.error("No se pudo redirigir tras ViewExpiredException a {}: {}", targetUrl, ioEx.getMessage(), ioEx);
                    throw new FacesException("Error redirigiendo tras expiracion de vista JSF.", ioEx);
                }
            }
        }

        getWrapped().handle();
    }

    private ViewExpiredException findViewExpiredException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ViewExpiredException vee) {
                return vee;
            }
            current = current.getCause();
        }
        return null;
    }
}
