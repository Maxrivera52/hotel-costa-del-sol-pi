package com.utp.hotelcostadelsol.config;

import java.util.function.Supplier;

/**
 * Contrato funcional para ejecutar operaciones de negocio dentro de una transaccion atomica.
 */
@FunctionalInterface
public interface TransactionRunner {
    <T> T execute(Supplier<T> action);

    static <T> T directExecute(Supplier<T> action) {
        return action.get();
    }
}
