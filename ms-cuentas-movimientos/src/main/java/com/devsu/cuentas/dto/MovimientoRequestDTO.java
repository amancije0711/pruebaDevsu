package com.devsu.cuentas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Datos para registrar un movimiento ({@code POST /movimientos}).
 *
 * <p>El {@code valor} siempre se envía positivo. El tipo define el signo con el
 * que se guarda: un {@code DEPOSITO} suma y un {@code RETIRO} resta.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoRequestDTO {

    /** Fecha contable del movimiento. */
    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fecha;

    /** {@code DEPOSITO} o {@code RETIRO}, sin distinguir mayúsculas. */
    @NotBlank(message = "El tipo de movimiento es obligatorio")
    private String tipoMovimiento;

    /** Monto del movimiento. Debe ser mayor que cero. */
    @NotNull(message = "El valor es obligatorio")
    @Positive(message = "El valor debe ser mayor que cero. El tipo de movimiento define si suma o resta.")
    private BigDecimal valor;

    /** Cuenta sobre la que se aplica el movimiento. */
    @NotNull(message = "El número de cuenta es obligatorio")
    private UUID numeroCuenta;
}
