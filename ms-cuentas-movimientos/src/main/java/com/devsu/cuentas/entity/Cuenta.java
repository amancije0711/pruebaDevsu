package com.devsu.cuentas.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cuenta bancaria de un cliente (tabla {@code cuentas}).
 *
 * <p>{@code saldoInicial} es el monto de apertura y {@code saldoDisponible} el saldo
 * actual, que solo cambia con los movimientos. {@code clienteId} referencia a un
 * cliente de ms-personas-clientes, que está en otra base de datos.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cuentas")
public class Cuenta {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "numero_cuenta", nullable = false, updatable = false)
    private UUID numeroCuenta;

    @Column(name = "tipo_cuenta", nullable = false)
    @NotBlank(message = "El tipo de cuenta es obligatorio")
    private String tipoCuenta;

    @Column(name = "saldo_inicial", nullable = false, precision = 15, scale = 2)
    @NotNull(message = "El saldo inicial es obligatorio")
    @PositiveOrZero(message = "El saldo inicial no puede ser negativo")
    private BigDecimal saldoInicial;

    @Column(name = "saldo_disponible", nullable = false, precision = 15, scale = 2)
    private BigDecimal saldoDisponible;

    @Column(name = "estado", nullable = false)
    @NotNull(message = "El estado es obligatorio")
    private Boolean estado;

    @Column(name = "cliente_id", nullable = false)
    @NotNull(message = "El clienteId es obligatorio")
    private UUID clienteId;

    @OneToMany(mappedBy = "cuenta", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Movimiento> movimientos = new ArrayList<>();

    /** Al crear la cuenta, el saldo disponible arranca igual al saldo inicial. */
    @PrePersist
    public void prePersist() {
        if (this.saldoDisponible == null) {
            this.saldoDisponible = this.saldoInicial;
        }
    }
}
