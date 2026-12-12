package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;

import java.util.List;
import java.util.UUID;

public interface CuentaService {

    CuentaResponseDTO crear(CuentaRequestDTO dto);

    List<CuentaResponseDTO> listarTodas();

    CuentaResponseDTO buscarPorNumero(UUID numeroCuenta);

    CuentaResponseDTO actualizar(UUID numeroCuenta, CuentaRequestDTO dto);

    CuentaResponseDTO actualizarParcial(UUID numeroCuenta, CuentaRequestDTO dto);

    void eliminar(UUID numeroCuenta);

    void inactivarPorCliente(UUID clienteId);
}
