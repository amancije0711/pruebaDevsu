package com.devsu.personas.exception;

/** Una regla de negocio impide la operación, por ejemplo una identificación duplicada. Se responde con HTTP 400. */
public class BusinessException extends RuntimeException {

    /** @param message motivo del rechazo, que se devuelve al cliente */
    public BusinessException(String message) {
        super(message);
    }
}
