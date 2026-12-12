package com.devsu.cuentas.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class ClienteValidationService {

    // clienteId -> nombre
    private final Map<UUID, String> nombres  = new ConcurrentHashMap<>();
    // clienteId -> estado (true=activo, false=inactivo)
    private final Map<UUID, Boolean> estados = new ConcurrentHashMap<>();

    public void registrarCliente(UUID clienteId, String nombre) {
        nombres.put(clienteId, nombre);
        estados.put(clienteId, true); // al crearse siempre está activo
        log.info("Cliente registrado: clienteId={}, nombre={}", clienteId, nombre);
    }

    public void actualizarEstado(UUID clienteId, boolean estado) {
        estados.put(clienteId, estado);
        log.info("Estado actualizado: clienteId={}, estado={}", clienteId, estado);
    }

    public boolean clienteExiste(UUID clienteId) {
        return nombres.containsKey(clienteId);
    }

    public boolean clienteActivo(UUID clienteId) {
        return estados.getOrDefault(clienteId, false);
    }

    public String getNombreCliente(UUID clienteId) {
        return nombres.getOrDefault(clienteId, clienteId.toString());
    }
}
