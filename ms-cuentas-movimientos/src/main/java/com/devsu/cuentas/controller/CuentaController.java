package com.devsu.cuentas.controller;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.service.CuentaService;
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
 * API REST de cuentas ({@code /cuentas}).
 */
@Tag(name = "Cuentas", description = "CRUD de cuentas")
@RestController
@RequestMapping("/cuentas")
@RequiredArgsConstructor
public class CuentaController {

    private final CuentaService cuentaService;

    /**
     * Crea una cuenta para un cliente registrado.
     *
     * @param dto datos de la cuenta
     * @return 201 con la cuenta creada; 400 si los datos son inválidos o el cliente no está registrado
     */
    @Operation(summary = "Crear cuenta",
            description = "El número de cuenta lo genera el sistema. El cliente debe existir en ms-personas-clientes.")
    @PostMapping
    public ResponseEntity<CuentaResponseDTO> crear(@Valid @RequestBody CuentaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cuentaService.crear(dto));
    }

    /**
     * Lista todas las cuentas.
     *
     * @return 200 con las cuentas
     */
    @Operation(summary = "Listar cuentas")
    @GetMapping
    public ResponseEntity<List<CuentaResponseDTO>> listarTodas() {
        return ResponseEntity.ok(cuentaService.listarTodas());
    }

    /**
     * Busca una cuenta por su número.
     *
     * @param numeroCuenta número de la cuenta
     * @return 200 con la cuenta; 404 si no existe
     */
    @Operation(summary = "Buscar cuenta por número")
    @GetMapping("/{numeroCuenta}")
    public ResponseEntity<CuentaResponseDTO> buscarPorNumero(@PathVariable UUID numeroCuenta) {
        return ResponseEntity.ok(cuentaService.buscarPorNumero(numeroCuenta));
    }

    /**
     * Reemplaza los datos de una cuenta.
     *
     * @param numeroCuenta número de la cuenta
     * @param dto          datos nuevos, todos obligatorios
     * @return 200 con la cuenta actualizada; 400 si los datos son inválidos; 404 si no existe
     */
    @Operation(summary = "Actualizar cuenta", description = "El saldo disponible no cambia: solo lo modifican los movimientos.")
    @PutMapping("/{numeroCuenta}")
    public ResponseEntity<CuentaResponseDTO> actualizar(
            @PathVariable UUID numeroCuenta,
            @Valid @RequestBody CuentaRequestDTO dto) {
        return ResponseEntity.ok(cuentaService.actualizar(numeroCuenta, dto));
    }

    /**
     * Actualiza solo los campos enviados.
     *
     * @param numeroCuenta número de la cuenta
     * @param dto          campos a cambiar
     * @return 200 con la cuenta actualizada; 400 si un valor es inválido; 404 si no existe
     */
    @Operation(summary = "Actualizar cuenta parcialmente", description = "Solo cambia los campos enviados.")
    @PatchMapping("/{numeroCuenta}")
    public ResponseEntity<CuentaResponseDTO> actualizarParcial(
            @PathVariable UUID numeroCuenta,
            @RequestBody CuentaRequestDTO dto) {
        return ResponseEntity.ok(cuentaService.actualizarParcial(numeroCuenta, dto));
    }

    /**
     * Elimina una cuenta.
     *
     * @param numeroCuenta número de la cuenta
     * @return 204 si se eliminó; 404 si no existe
     */
    @Operation(summary = "Eliminar cuenta")
    @DeleteMapping("/{numeroCuenta}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID numeroCuenta) {
        cuentaService.eliminar(numeroCuenta);
        return ResponseEntity.noContent().build();
    }
}
