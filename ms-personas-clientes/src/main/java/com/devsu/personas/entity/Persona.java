package com.devsu.personas.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Datos personales comunes, heredados por {@link Cliente}.
 *
 * <p>Es {@code @MappedSuperclass}: no tiene tabla propia; sus columnas
 * se guardan en la tabla de la entidad hija.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@MappedSuperclass
public abstract class Persona {

    @Column(name = "identificacion", nullable = false, unique = true)
    @NotBlank(message = "La identificación es obligatoria")
    private String identificacion;

    @Column(name = "nombre", nullable = false)
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @Column(name = "genero")
    private String genero;

    @Column(name = "edad")
    @Positive(message = "La edad debe ser un valor positivo")
    private Integer edad;

    @Column(name = "direccion")
    private String direccion;

    @Column(name = "telefono")
    private String telefono;
}
