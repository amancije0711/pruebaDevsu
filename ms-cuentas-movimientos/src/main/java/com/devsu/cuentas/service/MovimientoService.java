package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.MovimientoResultado;
import com.devsu.cuentas.dto.ReporteDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MovimientoService {

    /**
     * Registra un movimiento.
     *
     * @param idempotencyKey clave opcional. Si ya se usó con los mismos datos,
     *                       devuelve el movimiento original sin aplicarlo otra vez.
     */
    MovimientoResultado crear(MovimientoRequestDTO dto, String idempotencyKey);

    /** Registra un movimiento sin clave de idempotencia. */
    default MovimientoResponseDTO crear(MovimientoRequestDTO dto) {
        return crear(dto, null).movimiento();
    }

    List<MovimientoResponseDTO> listarTodos();

    MovimientoResponseDTO buscarPorId(UUID id);

    List<MovimientoResponseDTO> listarPorCuenta(UUID numeroCuenta);

    List<ReporteDTO> generarReporte(LocalDate fechaInicio, LocalDate fechaFin, UUID clienteId);
}
