package com.devsu.cuentas.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Depósito o retiro sobre una cuenta (tabla {@code movimientos}).
 *
 * <p>{@code valor} se guarda con signo: positivo para un depósito y negativo para
 * un retiro. {@code saldo} es el saldo de la cuenta después del movimiento.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "movimientos")
public class Movimiento {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fecha", nullable = false)
    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fecha;

    @Column(name = "tipo_movimiento", nullable = false)
    @NotBlank(message = "El tipo de movimiento es obligatorio")
    private String tipoMovimiento;

    @Column(name = "valor", nullable = false, precision = 15, scale = 2)
    @NotNull(message = "El valor es obligatorio")
    private BigDecimal valor;

    @Column(name = "saldo", nullable = false, precision = 15, scale = 2)
    private BigDecimal saldo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "numero_cuenta", nullable = false)
    private Cuenta cuenta;

    /**
     * Clave de idempotencia enviada por el cliente en el header Idempotency-Key.
     * Es única: la misma clave no puede generar dos movimientos.
     * Es opcional, por eso admite null.
     */
    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;
}
