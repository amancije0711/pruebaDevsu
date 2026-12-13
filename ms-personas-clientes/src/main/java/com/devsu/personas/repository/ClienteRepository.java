package com.devsu.personas.repository;

import com.devsu.personas.entity.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/** Acceso a datos de los clientes. */
@Repository
public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    /**
     * Busca un cliente por su número de documento.
     *
     * @param identificacion número de documento
     * @return el cliente, si existe
     */
    Optional<Cliente> findByIdentificacion(String identificacion);

    /**
     * Indica si ya existe un cliente con ese número de documento.
     *
     * @param identificacion número de documento
     * @return {@code true} si existe
     */
    boolean existsByIdentificacion(String identificacion);
}
