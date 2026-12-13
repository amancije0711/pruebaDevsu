package com.devsu.cuentas.exception;

/** Una regla de negocio impide la operación, por ejemplo una cuenta inactiva o un cliente no registrado. Se responde con HTTP 400. */
public class BusinessException extends RuntimeException {

    /** @param message motivo del rechazo, que se devuelve al cliente */
    public BusinessException(String message) {
        super(message);
    }
}
