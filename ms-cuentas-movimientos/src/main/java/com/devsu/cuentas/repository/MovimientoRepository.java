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

@Repository
public interface MovimientoRepository extends JpaRepository<Movimiento, UUID> {

    List<Movimiento> findByCuentaNumeroCuenta(UUID numeroCuenta);

    Optional<Movimiento> findByIdempotencyKey(String idempotencyKey);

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
