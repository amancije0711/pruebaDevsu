package com.devsu.personas.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configura la documentación OpenAPI (Swagger UI) del microservicio de clientes. */
@Configuration
public class OpenApiConfig {

    /**
     * Define el título, la versión y la descripción de la API.
     *
     * @return la definición OpenAPI que muestra Swagger UI
     */
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("MS Personas & Clientes API")
                        .version("1.0.0")
                        .description("CRUD de clientes. Al crear un cliente se publica un evento en RabbitMQ hacia ms-cuentas-movimientos.")
                        .contact(new Contact()
                                .name("Devsu Team")
                                .email("devsu@example.com")));
    }
}
