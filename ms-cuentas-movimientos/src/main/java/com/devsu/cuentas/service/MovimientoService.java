package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.ReporteDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MovimientoService {

    MovimientoResponseDTO crear(MovimientoRequestDTO dto);

    List<MovimientoResponseDTO> listarTodos();

    MovimientoResponseDTO buscarPorId(UUID id);

    List<MovimientoResponseDTO> listarPorCuenta(UUID numeroCuenta);

    List<ReporteDTO> generarReporte(LocalDate fechaInicio, LocalDate fechaFin, UUID clienteId);
}
