package com.devsu.cuentas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de salida para el endpoint GET /reportes
 * Cada registro representa un movimiento enriquecido con datos de la cuenta.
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
