package com.devsu.cuentas.controller;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.MovimientoResultado;
import com.devsu.cuentas.dto.ReporteDTO;
import com.devsu.cuentas.service.MovimientoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * API REST de movimientos ({@code /movimientos}) y del reporte de estado de cuenta
 * ({@code /reportes}).
 */
@Tag(name = "Movimientos", description = "Depósitos, retiros y reporte de estado de cuenta")
@RestController
@RequiredArgsConstructor
public class MovimientoController {

    /** Header con la clave de idempotencia que envía el cliente. */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    /** Header de respuesta que indica si se devolvió un movimiento ya registrado. */
    public static final String IDEMPOTENT_REPLAYED_HEADER = "Idempotent-Replayed";

    private final MovimientoService movimientoService;

    /**
     * Registra un depósito o un retiro.
     *
     * <p>Si se envía {@code Idempotency-Key} y esa clave ya se usó con los mismos datos,
     * devuelve el movimiento original sin aplicarlo otra vez, con el header
     * {@code Idempotent-Replayed: true}.</p>
     *
     * @param dto            datos del movimiento
     * @param idempotencyKey clave opcional para reintentar sin duplicar el movimiento
     * @return 201 con el movimiento; 400 si los datos son inválidos o no hay saldo
     *         ({@code {"error": "Saldo no disponible"}}); 404 si la cuenta no existe;
     *         409 si la clave ya se usó con otros datos
     */
    @Operation(summary = "Registrar movimiento",
            description = "El valor se envía positivo; un RETIRO se guarda con signo negativo. "
                    + "Un retiro que deja el saldo negativo responde 400 {\"error\": \"Saldo no disponible\"}.")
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

    /**
     * Lista todos los movimientos.
     *
     * @return 200 con los movimientos
     */
    @Operation(summary = "Listar movimientos")
    @GetMapping("/movimientos")
    public ResponseEntity<List<MovimientoResponseDTO>> listarTodos() {
        return ResponseEntity.ok(movimientoService.listarTodos());
    }

    /**
     * Busca un movimiento por su identificador.
     *
     * @param id identificador del movimiento
     * @return 200 con el movimiento; 404 si no existe
     */
    @Operation(summary = "Buscar movimiento por id")
    @GetMapping("/movimientos/{id}")
    public ResponseEntity<MovimientoResponseDTO> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(movimientoService.buscarPorId(id));
    }

    /**
     * Lista los movimientos de una cuenta.
     *
     * @param numeroCuenta número de la cuenta
     * @return 200 con los movimientos de la cuenta
     */
    @Operation(summary = "Listar movimientos de una cuenta")
    @GetMapping("/cuentas/{numeroCuenta}/movimientos")
    public ResponseEntity<List<MovimientoResponseDTO>> listarPorCuenta(@PathVariable UUID numeroCuenta) {
        return ResponseEntity.ok(movimientoService.listarPorCuenta(numeroCuenta));
    }

    /**
     * Reporte de estado de cuenta de un cliente en un rango de fechas (F4).
     *
     * @param fechaInicio primer día del rango (formato {@code yyyy-MM-dd}), incluido
     * @param fechaFin    último día del rango (formato {@code yyyy-MM-dd}), incluido
     * @param clienteId   cliente del reporte
     * @return 200 con un registro por movimiento; 400 si falta un parámetro o tiene formato inválido
     */
    @Operation(summary = "Reporte de estado de cuenta",
            description = "Movimientos del cliente entre fechaInicio y fechaFin (incluidas), con los datos de cada cuenta.")
    @GetMapping("/reportes")
    public ResponseEntity<List<ReporteDTO>> generarReporte(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam UUID clienteId) {
        return ResponseEntity.ok(movimientoService.generarReporte(fechaInicio, fechaFin, clienteId));
    }
}
