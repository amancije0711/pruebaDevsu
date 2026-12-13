package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;

import java.util.List;
import java.util.UUID;

/**
 * Operaciones CRUD sobre las cuentas.
 */
public interface CuentaService {

    /**
     * Crea una cuenta. El número de cuenta lo genera el sistema y el saldo
     * disponible arranca igual al saldo inicial.
     *
     * @param dto datos de la cuenta
     * @return la cuenta creada
     * @throws com.devsu.cuentas.exception.BusinessException si MS2 no tiene registrado el
     *                                                       {@code clienteId} (no llegó su evento de creación)
     */
    CuentaResponseDTO crear(CuentaRequestDTO dto);

    /**
     * Lista todas las cuentas.
     *
     * @return las cuentas; lista vacía si no hay ninguna
     */
    List<CuentaResponseDTO> listarTodas();

    /**
     * Busca una cuenta por su número.
     *
     * @param numeroCuenta número de la cuenta
     * @return la cuenta encontrada
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException si no existe
     */
    CuentaResponseDTO buscarPorNumero(UUID numeroCuenta);

    /**
     * Reemplaza los datos de una cuenta. El saldo disponible no se modifica:
     * solo cambia con los movimientos.
     *
     * @param numeroCuenta número de la cuenta
     * @param dto          datos nuevos, todos obligatorios
     * @return la cuenta actualizada
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException si la cuenta no existe
     * @throws com.devsu.cuentas.exception.BusinessException         si se cambia a un {@code clienteId}
     *                                                               no registrado
     */
    CuentaResponseDTO actualizar(UUID numeroCuenta, CuentaRequestDTO dto);

    /**
     * Actualiza solo los campos que vienen con valor. El saldo disponible no se modifica.
     *
     * @param numeroCuenta número de la cuenta
     * @param dto          campos a cambiar; los {@code null} se ignoran
     * @return la cuenta actualizada
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException si la cuenta no existe
     * @throws com.devsu.cuentas.exception.BusinessException         si se cambia a un {@code clienteId}
     *                                                               no registrado
     */
    CuentaResponseDTO actualizarParcial(UUID numeroCuenta, CuentaRequestDTO dto);

    /**
     * Elimina una cuenta. Hoy también se eliminan sus movimientos.
     *
     * @param numeroCuenta número de la cuenta
     * @throws com.devsu.cuentas.exception.ResourceNotFoundException si la cuenta no existe
     */
    void eliminar(UUID numeroCuenta);
}
