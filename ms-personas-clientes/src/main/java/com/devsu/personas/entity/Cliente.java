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

/**
 * Cliente del banco: una {@link Persona} con credenciales y estado.
 *
 * <p>Se guarda en la tabla {@code clientes}. La identificación (cédula) es única,
 * pero la llave primaria es el {@code clienteId}.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "clientes")
public class Cliente extends Persona {

    /** Llave primaria. UUID generado por Hibernate al guardar. */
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

    /**
     * Crea un cliente nuevo. El {@code clienteId} lo asigna Hibernate al guardar.
     *
     * @param identificacion número de documento, único
     * @param nombre         nombre completo
     * @param genero         género
     * @param edad           edad en años
     * @param direccion      dirección
     * @param telefono       teléfono
     * @param contrasena     contraseña ya cifrada
     * @param estado         {@code true} si está activo
     */
    public Cliente(String identificacion, String nombre, String genero,
                   Integer edad, String direccion, String telefono,
                   String contrasena, Boolean estado) {
        super(identificacion, nombre, genero, edad, direccion, telefono);
        this.contrasena = contrasena;
        this.estado = estado;
    }
}
