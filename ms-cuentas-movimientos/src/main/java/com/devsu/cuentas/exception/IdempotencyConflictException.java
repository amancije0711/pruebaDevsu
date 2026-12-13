package com.devsu.cuentas.exception;

/**
 * Se lanza cuando una Idempotency-Key ya usada llega con datos distintos a los
 * del movimiento original. Se responde con HTTP 409.
 */
public class IdempotencyConflictException extends RuntimeException {

    /** @param idempotencyKey clave que ya se usó con otros datos */
    public IdempotencyConflictException(String idempotencyKey) {
        super("La Idempotency-Key '" + idempotencyKey + "' ya se usó con datos distintos.");
    }
}
