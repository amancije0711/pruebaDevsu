package com.devsu.cuentas.repository;

import com.devsu.cuentas.entity.Movimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Acceso a datos de los movimientos. */
@Repository
public interface MovimientoRepository extends JpaRepository<Movimiento, UUID> {

    /**
     * Lista los movimientos de una cuenta.
     *
     * @param numeroCuenta número de la cuenta
     * @return sus movimientos
     */
    List<Movimiento> findByCuentaNumeroCuenta(UUID numeroCuenta);

    /**
     * Busca el movimiento registrado con una clave de idempotencia.
     *
     * @param idempotencyKey clave del header {@code Idempotency-Key}
     * @return el movimiento, si la clave ya se usó
     */
    Optional<Movimiento> findByIdempotencyKey(String idempotencyKey);

    /**
     * Movimientos de un cliente en un rango de fechas, para el reporte (F4).
     *
     * @param fechaInicio primer día del rango, incluido
     * @param fechaFin    último día del rango, incluido
     * @param clienteId   cliente del reporte
     * @return los movimientos ordenados por fecha
     */
    @Query("""
            SELECT m FROM Movimiento m
            JOIN m.cuenta c
            WHERE m.fecha BETWEEN :fechaInicio AND :fechaFin
            AND c.clienteId = :clienteId
            ORDER BY m.fecha ASC
            """)
    List<Movimiento> findReporte(
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin,
            @Param("clienteId") UUID clienteId
    );
}
