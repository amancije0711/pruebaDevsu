package com.devsu.personas.exception;

/** El recurso solicitado no existe. Se responde con HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    /** @param message mensaje que se devuelve al cliente */
    public ResourceNotFoundException(String message) {
        super(message);
    }

    /**
     * Arma el mensaje {@code "<recurso> no encontrado con <campo>: '<valor>'"}.
     *
     * @param resource nombre del recurso, por ejemplo {@code Cuenta}
     * @param field    campo de búsqueda
     * @param value    valor buscado
     */
    public ResourceNotFoundException(String resource, String field, String value) {
        super(String.format("%s no encontrado con %s: '%s'", resource, field, value));
    }
}
