package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.MovimientoResultado;
import com.devsu.cuentas.dto.ReporteDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Operaciones sobre los movimientos de las cuentas y el reporte de estado de cuenta.
 */
public interface MovimientoService {

    /**
     * Registra un depósito o un retiro y actualiza el saldo disponible de la cuenta.
     *
     * <p>Los movimientos sobre una misma cuenta se procesan de a uno (bloqueo
     * pesimista), así que dos retiros simultáneos nunca dejan el saldo negativo.</p>
     *
     * @param dto            datos del movimiento; el valor es positivo y el tipo define el signo
     * @param idempotencyKey clave opcional del header {@code Idempotency-Key}. Si ya se
     *                       usó con los mismos datos, se devuelve el movimiento original
     *                       sin aplicarlo otra vez. Puede ser {@code null}
     * @return el movimiento y si fue una repetición de una clave ya usada
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException     si la cuenta no existe
     * @throws com.devsu.cuentas.exception.SaldoInsuficienteException   si un retiro deja el saldo negativo
     * @throws com.devsu.cuentas.exception.IdempotencyConflictException si la clave ya se usó con otros datos
     * @throws com.devsu.cuentas.exception.BusinessException            si la cuenta está inactiva, el cliente
     *                                                                  está inhabilitado, el tipo es inválido
     *                                                                  o la clave está vacía o es muy larga
     */
    MovimientoResultado crear(MovimientoRequestDTO dto, String idempotencyKey);

    /**
     * Registra un movimiento sin clave de idempotencia.
     *
     * @param dto datos del movimiento
     * @return el movimiento registrado
     * @see #crear(MovimientoRequestDTO, String)
     */
    default MovimientoResponseDTO crear(MovimientoRequestDTO dto) {
        return crear(dto, null).movimiento();
    }

    /**
     * Lista todos los movimientos registrados.
     *
     * @return los movimientos; lista vacía si no hay ninguno
     */
    List<MovimientoResponseDTO> listarTodos();

    /**
     * Busca un movimiento por su identificador.
     *
     * @param id identificador del movimiento
     * @return el movimiento encontrado
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException si no existe
     */
    MovimientoResponseDTO buscarPorId(UUID id);

    /**
     * Lista los movimientos de una cuenta.
     *
     * @param numeroCuenta número de la cuenta
     * @return los movimientos de la cuenta; lista vacía si no tiene o si la cuenta no existe
     */
    List<MovimientoResponseDTO> listarPorCuenta(UUID numeroCuenta);

    /**
     * Genera el reporte de estado de cuenta de un cliente (F4): sus movimientos
     * en un rango de fechas, con los datos de la cuenta de cada uno.
     *
     * @param fechaInicio primer día del rango, incluido
     * @param fechaFin    último día del rango, incluido
     * @param clienteId   cliente del reporte
     * @return un registro por movimiento, ordenado por fecha; lista vacía si no hay movimientos
     */
    List<ReporteDTO> generarReporte(LocalDate fechaInicio, LocalDate fechaFin, UUID clienteId);
}
