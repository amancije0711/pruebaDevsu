package com.devsu.cuentas.config;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configuración de mensajería con RabbitMQ. */
@Configuration
public class RabbitMQConfig {

    /**
     * Usa JSON (Jackson) como formato de los mensajes de RabbitMQ.
     *
     * @return el conversor de mensajes JSON
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
