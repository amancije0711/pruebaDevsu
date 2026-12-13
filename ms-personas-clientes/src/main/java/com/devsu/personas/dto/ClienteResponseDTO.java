package com.devsu.personas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Datos de un cliente que devuelve la API. No incluye la contraseña. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClienteResponseDTO {

    private UUID clienteId;
    private String identificacion;
    private String nombre;
    private String genero;
    private Integer edad;
    private String direccion;
    private String telefono;
    private Boolean estado;
}
