package com.utp.hotelcostadelsol.config;

import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;

/**
 * Fabrica JSF que envuelve el {@link ExceptionHandler} por defecto con
 * {@link ViewExpiredExceptionHandler} para recuperar vistas expiradas y con
 * {@link DataAccessExceptionHandler} para las fallas de base de datos no controladas.
 */
public class ViewExpiredExceptionHandlerFactory extends ExceptionHandlerFactory {

    public ViewExpiredExceptionHandlerFactory(ExceptionHandlerFactory wrapped) {
        super(wrapped);
    }

    @Override
    public ExceptionHandler getExceptionHandler() {
        return new DataAccessExceptionHandler(new ViewExpiredExceptionHandler(getWrapped().getExceptionHandler()));
    }
}
