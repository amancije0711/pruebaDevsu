package com.devsu.cuentas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Un registro del reporte de estado de cuenta ({@code GET /reportes}).
 *
 * <p>Cada registro es un movimiento con los datos de su cuenta.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteDTO {

    private LocalDate fecha;
    private String cliente;         // nombre del cliente (clienteId como referencia)
    private String numeroCuenta;
    private String tipoCuenta;
    private BigDecimal saldoInicial;
    private Boolean estado;
    private String movimiento;      // "DEPOSITO" | "RETIRO"
    private BigDecimal valor;
    private BigDecimal saldoDisponible;
}
