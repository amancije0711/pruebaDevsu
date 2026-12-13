package com.devsu.cuentas.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro en memoria de los clientes recibidos por RabbitMQ desde
 * ms-personas-clientes. Se usa para validar la integridad referencial al
 * crear una cuenta y para saber si un cliente fue inhabilitado.
 */
@Slf4j
@Service
public class ClienteValidationService {

    // clienteId -> nombre
    private final Map<UUID, String> nombres = new ConcurrentHashMap<>();
    // clienteId -> estado (true = activo, false = inactivo)
    private final Map<UUID, Boolean> estados = new ConcurrentHashMap<>();

    public void registrarCliente(UUID clienteId, String nombre) {
        nombres.put(clienteId, nombre);
        estados.put(clienteId, true);
        log.info("Cliente registrado: clienteId={}, nombre={}", clienteId, nombre);
    }

    public void actualizarEstado(UUID clienteId, boolean estado) {
        estados.put(clienteId, estado);
        log.info("Estado actualizado: clienteId={}, estado={}", clienteId, estado);
    }

    public boolean clienteExiste(UUID clienteId) {
        return nombres.containsKey(clienteId);
    }

    /**
     * true solo si MS2 recibió un evento que marca al cliente como inactivo.
     * Un cliente del que no se tiene información no se considera inactivo.
     */
    public boolean clienteInactivo(UUID clienteId) {
        return Boolean.FALSE.equals(estados.get(clienteId));
    }

    public String getNombreCliente(UUID clienteId) {
        return nombres.getOrDefault(clienteId, clienteId.toString());
    }
}
