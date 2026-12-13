package com.devsu.cuentas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Punto de entrada del microservicio de cuentas y movimientos (puerto 8082). */
@SpringBootApplication
public class MsCuentasMovimientosApplication {

    /**
     * Arranca la aplicación Spring Boot.
     *
     * @param args argumentos de línea de comandos
     */
    public static void main(String[] args) {
        SpringApplication.run(MsCuentasMovimientosApplication.class, args);
    }
}
