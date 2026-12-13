package com.devsu.cuentas.repository;

import com.devsu.cuentas.entity.Cuenta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Acceso a datos de las cuentas. */
@Repository
public interface CuentaRepository extends JpaRepository<Cuenta, UUID> {

    /**
     * Lista las cuentas de un cliente.
     *
     * @param clienteId identificador del cliente
     * @return sus cuentas; lista vacía si no tiene
     */
    List<Cuenta> findByClienteId(UUID clienteId);

    /**
     * Lee la cuenta con bloqueo pesimista (SELECT ... FOR UPDATE).
     * Mientras dure la transacción, cualquier otro movimiento sobre la misma
     * cuenta espera a que termine, así que siempre lee el saldo ya actualizado.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cuenta c WHERE c.numeroCuenta = :numeroCuenta")
    Optional<Cuenta> findByIdForUpdate(@Param("numeroCuenta") UUID numeroCuenta);
}
