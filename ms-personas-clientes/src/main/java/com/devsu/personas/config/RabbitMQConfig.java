package com.devsu.personas.config;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configuración de mensajería con RabbitMQ. */
@Configuration
public class RabbitMQConfig {

    /**
     * Configura Jackson como serializador de mensajes RabbitMQ,
     * así los payloads viajan como JSON legible.
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
