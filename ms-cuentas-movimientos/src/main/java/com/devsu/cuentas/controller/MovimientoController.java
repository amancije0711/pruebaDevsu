package com.devsu.cuentas.controller;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.MovimientoResultado;
import com.devsu.cuentas.dto.ReporteDTO;
import com.devsu.cuentas.service.MovimientoService;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class MovimientoController {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    public static final String IDEMPOTENT_REPLAYED_HEADER = "Idempotent-Replayed";

    private final MovimientoService movimientoService;

    /**
     * Registra un movimiento.
     * Si se envía el header Idempotency-Key y esa clave ya se usó con los mismos
     * datos, devuelve el movimiento original (201) sin aplicarlo otra vez y con
     * el header Idempotent-Replayed: true.
     */
    @PostMapping("/movimientos")
    public ResponseEntity<MovimientoResponseDTO> crear(
            @Valid @RequestBody MovimientoRequestDTO dto,
            @Parameter(description = "Clave única por operación (por ejemplo, un UUID) para reintentar sin duplicar el movimiento")
            @RequestHeader(value = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey) {
        MovimientoResultado resultado = movimientoService.crear(dto, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(IDEMPOTENT_REPLAYED_HEADER, String.valueOf(resultado.repetido()))
                .body(resultado.movimiento());
    }

    @GetMapping("/movimientos")
    public ResponseEntity<List<MovimientoResponseDTO>> listarTodos() {
        return ResponseEntity.ok(movimientoService.listarTodos());
    }

    @GetMapping("/movimientos/{id}")
    public ResponseEntity<MovimientoResponseDTO> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(movimientoService.buscarPorId(id));
    }

    @GetMapping("/cuentas/{numeroCuenta}/movimientos")
    public ResponseEntity<List<MovimientoResponseDTO>> listarPorCuenta(@PathVariable UUID numeroCuenta) {
        return ResponseEntity.ok(movimientoService.listarPorCuenta(numeroCuenta));
    }

    @GetMapping("/reportes")
    public ResponseEntity<List<ReporteDTO>> generarReporte(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam UUID clienteId) {
        return ResponseEntity.ok(movimientoService.generarReporte(fechaInicio, fechaFin, clienteId));
    }
}
