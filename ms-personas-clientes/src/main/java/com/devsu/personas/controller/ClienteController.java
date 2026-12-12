package com.devsu.personas.controller;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;
import com.devsu.personas.service.ClienteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    @PostMapping
    public ResponseEntity<ClienteResponseDTO> crear(@Valid @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteService.crear(dto));
    }

    @GetMapping
    public ResponseEntity<List<ClienteResponseDTO>> listarTodos() {
        return ResponseEntity.ok(clienteService.listarTodos());
    }

    @GetMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> buscarPorId(@PathVariable UUID clienteId) {
        return ResponseEntity.ok(clienteService.buscarPorClienteId(clienteId));
    }

    @PutMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> actualizar(
            @PathVariable UUID clienteId,
            @Valid @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.ok(clienteService.actualizar(clienteId, dto));
    }

    @PatchMapping("/{clienteId}")
    public ResponseEntity<ClienteResponseDTO> actualizarParcial(
            @PathVariable UUID clienteId,
            @RequestBody ClienteRequestDTO dto) {
        return ResponseEntity.ok(clienteService.actualizarParcial(clienteId, dto));
    }

    @DeleteMapping("/{clienteId}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID clienteId) {
        clienteService.eliminar(clienteId);
        return ResponseEntity.noContent().build();
    }
}
