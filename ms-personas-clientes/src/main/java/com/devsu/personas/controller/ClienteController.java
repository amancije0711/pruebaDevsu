package com.devsu.personas.controller;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;
import com.devsu.personas.service.ClienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * API REST de clientes ({@code /clientes}).
 */
@Tag(name = "Clientes", description = "CRUD de clientes")
@RestController
@RequestMapping("/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    /**
     * Crea un cliente y publica el evento de creación para ms-cuentas-movimientos.
     *
     * @param dto datos del cliente
     * @return 201 con el cliente creado; 400 si los datos son inválidos o la identificación ya existe
     */
    @Operation(summary = "Crear cliente",
            description = "El clienteId lo genera el sistema. La contraseña se guarda cifrada y no se devuelve.")
    @PostMapping
    public ResponseEntity<ClienteResponseDTO> crear(@Valid @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteService.crear(dto));
    }

    /**
     * Lista todos los clientes.
     *
     * @return 200 con los clientes
     */
    @Operation(summary = "Listar clientes")
    @GetMapping
    public ResponseEntity<List<ClienteResponseDTO>> listarTodos() {
        return ResponseEntity.ok(clienteService.listarTodos());
    }

    /**
     * Busca un cliente por su identificador.
     *
     * @param clienteId identificador del cliente
     * @return 200 con el cliente; 404 si no existe
     */
    @Operation(summary = "Buscar cliente por clienteId")
    @GetMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> buscarPorId(@PathVariable UUID clienteId) {
        return ResponseEntity.ok(clienteService.buscarPorClienteId(clienteId));
    }

    /**
     * Reemplaza los datos de un cliente.
     *
     * @param clienteId identificador del cliente
     * @param dto       datos nuevos, todos obligatorios
     * @return 200 con el cliente actualizado; 400 si los datos son inválidos; 404 si no existe
     */
    @Operation(summary = "Actualizar cliente", description = "Publica el estado del cliente para ms-cuentas-movimientos.")
    @PutMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> actualizar(
            @PathVariable UUID clienteId,
            @Valid @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.ok(clienteService.actualizar(clienteId, dto));
    }

    /**
     * Actualiza solo los campos enviados, por ejemplo para inhabilitar al cliente
     * con {@code {"estado": false}}.
     *
     * @param clienteId identificador del cliente
     * @param dto       campos a cambiar
     * @return 200 con el cliente actualizado; 400 si un valor es inválido; 404 si no existe
     */
    @Operation(summary = "Actualizar cliente parcialmente",
            description = "Solo cambia los campos enviados. Si cambia el estado, se publica para ms-cuentas-movimientos.")
    @PatchMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> actualizarParcial(
            @PathVariable UUID clienteId,
            @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.ok(clienteService.actualizarParcial(clienteId, dto));
    }

    /**
     * Elimina un cliente.
     *
     * @param clienteId identificador del cliente
     * @return 204 si se eliminó; 404 si no existe
     */
    @Operation(summary = "Eliminar cliente")
    @DeleteMapping("/{clienteId}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID clienteId) {
        clienteService.eliminar(clienteId);
        return ResponseEntity.noContent().build();
    }
}
