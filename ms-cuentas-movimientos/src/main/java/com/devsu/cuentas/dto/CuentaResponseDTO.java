package com.devsu.cuentas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/** Datos de una cuenta que devuelve la API, con su saldo disponible actual. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CuentaResponseDTO {

    private UUID numeroCuenta;
    private String tipoCuenta;
    private BigDecimal saldoInicial;
    private BigDecimal saldoDisponible;
    private Boolean estado;
    private UUID clienteId;
}
