package com.devsu.personas.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Publica en RabbitMQ los eventos de clientes que necesita ms-cuentas-movimientos.
 *
 * <p>Los eventos salen por el binding {@code clienteCreado-out-0} hacia el exchange
 * {@code cliente-creado}. Si RabbitMQ no está disponible, se registra una advertencia
 * y la operación del cliente no falla.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClienteEventPublisher {

    private final StreamBridge streamBridge;

    /**
     * Publicado al crear un cliente. MS2 lo usa para registrar el clienteId
     * y permitir la creación de cuentas.
     */
    public void publicarClienteCreado(String clienteId, String nombre) {
        Map<String, String> payload = new HashMap<>();
        payload.put("clienteId", clienteId);
        payload.put("nombre", nombre);
        payload.put("estado", "true");

        boolean sent = streamBridge.send("clienteCreado-out-0", payload);
        if (sent) {
            log.info("Evento 'clienteCreado' publicado para clienteId={}", clienteId);
        } else {
            log.warn("No se pudo publicar evento clienteCreado para clienteId={}.", clienteId);
        }
    }

    /**
     * Publicado al actualizar el estado de un cliente (activo/inactivo).
     * MS2 lo usa para saber si debe bloquear movimientos.
     */
    public void publicarEstadoCliente(String clienteId, boolean estado) {
        Map<String, String> payload = new HashMap<>();
        payload.put("clienteId", clienteId);
        payload.put("estado", String.valueOf(estado));

        boolean sent = streamBridge.send("clienteCreado-out-0", payload);
        if (sent) {
            log.info("Evento 'estadoCliente' publicado: clienteId={}, estado={}", clienteId, estado);
        } else {
            log.warn("No se pudo publicar evento estadoCliente para clienteId={}.", clienteId);
        }
    }
}
