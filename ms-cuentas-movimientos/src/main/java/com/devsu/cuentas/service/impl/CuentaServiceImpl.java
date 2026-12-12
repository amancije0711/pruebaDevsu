package com.devsu.cuentas.service.impl;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.entity.Cuenta;
import com.devsu.cuentas.exception.BusinessException;
import com.devsu.cuentas.exception.ResourceNotFoundException;
import com.devsu.cuentas.repository.CuentaRepository;
import com.devsu.cuentas.service.ClienteValidationService;
import com.devsu.cuentas.service.CuentaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CuentaServiceImpl implements CuentaService {

    private final CuentaRepository cuentaRepository;
    private final ClienteValidationService clienteValidationService;

    @Override
    @Transactional
    public CuentaResponseDTO crear(CuentaRequestDTO dto) {
        if (!clienteValidationService.clienteExiste(dto.getClienteId())) {
            throw new BusinessException(
                    "El clienteId '" + dto.getClienteId() + "' no está registrado. " +
                    "El cliente debe crearse primero en ms-personas-clientes."
            );
        }

        Cuenta cuenta = new Cuenta();
        cuenta.setTipoCuenta(dto.getTipoCuenta());
        cuenta.setSaldoInicial(dto.getSaldoInicial());
        cuenta.setSaldoDisponible(dto.getSaldoInicial());
        cuenta.setEstado(dto.getEstado());
        cuenta.setClienteId(dto.getClienteId());

        Cuenta guardada = cuentaRepository.save(cuenta);
        log.info("Cuenta creada con numeroCuenta={} para clienteId={}", guardada.getNumeroCuenta(), dto.getClienteId());
        return toResponseDTO(guardada);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CuentaResponseDTO> listarTodas() {
        return cuentaRepository.findAll().stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CuentaResponseDTO buscarPorNumero(UUID numeroCuenta) {
        return toResponseDTO(getCuenta(numeroCuenta));
    }

    @Override
    @Transactional
    public CuentaResponseDTO actualizar(UUID numeroCuenta, CuentaRequestDTO dto) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        cuenta.setTipoCuenta(dto.getTipoCuenta());
        cuenta.setSaldoInicial(dto.getSaldoInicial());
        cuenta.setEstado(dto.getEstado());
        cuenta.setClienteId(dto.getClienteId());
        return toResponseDTO(cuentaRepository.save(cuenta));
    }

    @Override
    @Transactional
    public CuentaResponseDTO actualizarParcial(UUID numeroCuenta, CuentaRequestDTO dto) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        if (dto.getTipoCuenta() != null)  cuenta.setTipoCuenta(dto.getTipoCuenta());
        if (dto.getSaldoInicial() != null) cuenta.setSaldoInicial(dto.getSaldoInicial());
        if (dto.getEstado() != null)       cuenta.setEstado(dto.getEstado());
        if (dto.getClienteId() != null)    cuenta.setClienteId(dto.getClienteId());
        return toResponseDTO(cuentaRepository.save(cuenta));
    }

    @Override
    @Transactional
    public void eliminar(UUID numeroCuenta) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        cuentaRepository.delete(cuenta);
        log.info("Cuenta eliminada: {}", numeroCuenta);
    }

    /**
     * Inactiva todas las cuentas de un cliente.
     * Usa REQUIRES_NEW para que el commit ocurra independientemente
     * de la transacción del movimiento que llama a este método.
     */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void inactivarPorCliente(UUID clienteId) {
        List<Cuenta> cuentas = cuentaRepository.findByClienteId(clienteId);
        cuentas.forEach(c -> c.setEstado(false));
        cuentaRepository.saveAll(cuentas);
        log.warn("Cuentas inactivadas para clienteId={}: {} cuenta(s)", clienteId, cuentas.size());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Cuenta getCuenta(UUID numeroCuenta) {
        return cuentaRepository.findById(numeroCuenta)
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta", "numeroCuenta", numeroCuenta.toString()));
    }

    private CuentaResponseDTO toResponseDTO(Cuenta c) {
        return new CuentaResponseDTO(
                c.getNumeroCuenta(),
                c.getTipoCuenta(),
                c.getSaldoInicial(),
                c.getSaldoDisponible(),
                c.getEstado(),
                c.getClienteId()
        );
    }
}
