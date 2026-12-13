package com.devsu.cuentas.messaging;

import com.devsu.cuentas.service.ClienteValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Consume los eventos de clientes publicados por ms-personas-clientes y mantiene
 * actualizado el {@link ClienteValidationService}.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class ClienteEventConsumer {

    private final ClienteValidationService clienteValidationService;

    /**
     * Recibe dos tipos de eventos desde MS1:
     *  - clienteCreado:  { clienteId, nombre, estado:"true" }
     *  - estadoCliente:  { clienteId, estado:"true|false" }
     *
     * Ambos viajan por el mismo exchange "cliente-creado".
     */
    @Bean
    public Consumer<Map<String, String>> clienteCreado() {
        return payload -> {
            UUID clienteId = UUID.fromString(payload.get("clienteId"));
            String nombre  = payload.get("nombre");
            boolean estado = Boolean.parseBoolean(payload.getOrDefault("estado", "true"));

            if (nombre != null) {
                // Evento de creación
                clienteValidationService.registrarCliente(clienteId, nombre);
            } else {
                // Evento de cambio de estado
                clienteValidationService.actualizarEstado(clienteId, estado);
                log.info("Estado del cliente actualizado vía RabbitMQ: clienteId={}, estado={}", clienteId, estado);
            }
        };
    }
}
