package com.devsu.cuentas.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("MS Cuentas & Movimientos API")
                        .version("1.0.0")
                        .description("""
                                Gestión de cuentas y movimientos bancarios.
                                - Retiro con saldo insuficiente devuelve HTTP 400 {"error": "Saldo no disponible"}.
                                - GET /reportes filtra por rango de fechas y clienteId.
                                - El clienteId debe existir previamente (recibido via RabbitMQ desde ms-personas-clientes).
                                """)
                        .contact(new Contact()
                                .name("Devsu Team")
                                .email("devsu@example.com")));
    }
}
