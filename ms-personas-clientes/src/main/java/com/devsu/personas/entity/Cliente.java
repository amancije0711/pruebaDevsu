package com.devsu.personas.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "clientes")
public class Cliente extends Persona {

    /**
     * clienteId: identificador de negocio generado por Hibernate (UUID v4).
     * Separado de la PK natural heredada (identificacion / cédula).
     */
    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "cliente_id", nullable = false, updatable = false)
    private UUID clienteId;

    @Column(name = "contrasena", nullable = false)
    @NotBlank(message = "La contraseña es obligatoria")
    private String contrasena;

    @Column(name = "estado", nullable = false)
    @NotNull(message = "El estado es obligatorio")
    private Boolean estado;

    public Cliente(String identificacion, String nombre, String genero,
                   Integer edad, String direccion, String telefono,
                   String contrasena, Boolean estado) {
        super(identificacion, nombre, genero, edad, direccion, telefono);
        this.contrasena = contrasena;
        this.estado = estado;
    }
}
