package com.devsu.personas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Punto de entrada del microservicio de personas y clientes (puerto 8081). */
@SpringBootApplication
public class MsPersonasClientesApplication {

    /**
     * Arranca la aplicación Spring Boot.
     *
     * @param args argumentos de línea de comandos
     */
    public static void main(String[] args) {
        SpringApplication.run(MsPersonasClientesApplication.class, args);
    }
}
