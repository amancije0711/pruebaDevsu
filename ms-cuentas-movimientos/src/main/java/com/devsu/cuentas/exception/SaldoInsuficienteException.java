package com.devsu.cuentas.exception;

/**
 * Un retiro dejaría la cuenta con saldo negativo (requerimiento F3).
 *
 * <p>Se responde con HTTP 400 y el cuerpo {@code {"error": "Saldo no disponible"}}.</p>
 */
public class SaldoInsuficienteException extends RuntimeException {

    /** Crea la excepción con el mensaje {@code "Saldo no disponible"}. */
    public SaldoInsuficienteException() {
        super("Saldo no disponible");
    }
}
