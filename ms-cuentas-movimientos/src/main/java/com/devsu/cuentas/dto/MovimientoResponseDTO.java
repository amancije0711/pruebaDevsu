package com.devsu.cuentas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Datos de un movimiento que devuelve la API.
 *
 * <p>{@code valor} tiene signo (negativo en un retiro) y {@code saldo} es el saldo de la
 * cuenta después del movimiento.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoResponseDTO {

    private UUID id;
    private LocalDate fecha;
    private String tipoMovimiento;
    private BigDecimal valor;
    private BigDecimal saldo;
    private UUID numeroCuenta;
}
