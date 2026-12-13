package com.devsu.cuentas.dto;

/**
 * Resultado de registrar un movimiento.
 *
 * @param movimiento el movimiento registrado
 * @param repetido   true si la Idempotency-Key ya se había usado y se devuelve
 *                   el movimiento original sin volver a aplicarlo
 */
public record MovimientoResultado(MovimientoResponseDTO movimiento, boolean repetido) {
}
