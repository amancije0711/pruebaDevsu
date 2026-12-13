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

/**
 * Implementación de {@link CuentaService}.
 *
 * <p>La integridad referencial con los clientes de MS1 se valida contra
 * {@link ClienteValidationService}, que se alimenta con los eventos de RabbitMQ.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CuentaServiceImpl implements CuentaService {

    private final CuentaRepository cuentaRepository;
    private final ClienteValidationService clienteValidationService;

    /** {@inheritDoc} */
    @Override
    @Transactional
    public CuentaResponseDTO crear(CuentaRequestDTO dto) {
        validarClienteRegistrado(dto.getClienteId());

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

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<CuentaResponseDTO> listarTodas() {
        return cuentaRepository.findAll().stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public CuentaResponseDTO buscarPorNumero(UUID numeroCuenta) {
        return toResponseDTO(getCuenta(numeroCuenta));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public CuentaResponseDTO actualizar(UUID numeroCuenta, CuentaRequestDTO dto) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        cambiarCliente(cuenta, dto.getClienteId());
        cuenta.setTipoCuenta(dto.getTipoCuenta());
        cuenta.setSaldoInicial(dto.getSaldoInicial());
        cuenta.setEstado(dto.getEstado());
        return toResponseDTO(cuentaRepository.save(cuenta));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public CuentaResponseDTO actualizarParcial(UUID numeroCuenta, CuentaRequestDTO dto) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        if (dto.getClienteId() != null)    cambiarCliente(cuenta, dto.getClienteId());
        if (dto.getTipoCuenta() != null)   cuenta.setTipoCuenta(dto.getTipoCuenta());
        if (dto.getSaldoInicial() != null) cuenta.setSaldoInicial(dto.getSaldoInicial());
        if (dto.getEstado() != null)       cuenta.setEstado(dto.getEstado());
        return toResponseDTO(cuentaRepository.save(cuenta));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void eliminar(UUID numeroCuenta) {
        Cuenta cuenta = getCuenta(numeroCuenta);
        cuentaRepository.delete(cuenta);
        log.info("Cuenta eliminada: {}", numeroCuenta);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Asigna la cuenta a otro cliente. Si el {@code clienteId} es el mismo, no valida
     * nada; así se pueden editar cuentas de clientes que MS2 no conoce por eventos
     * (por ejemplo, los cargados con BaseDatos.sql).
     */
    private void cambiarCliente(Cuenta cuenta, UUID nuevoClienteId) {
        if (!nuevoClienteId.equals(cuenta.getClienteId())) {
            validarClienteRegistrado(nuevoClienteId);
            cuenta.setClienteId(nuevoClienteId);
        }
    }

    /** Lanza {@link BusinessException} si MS2 no recibió el evento de creación del cliente. */
    private void validarClienteRegistrado(UUID clienteId) {
        if (!clienteValidationService.clienteExiste(clienteId)) {
            throw new BusinessException(
                    "El clienteId '" + clienteId + "' no está registrado. " +
                    "El cliente debe crearse primero en ms-personas-clientes."
            );
        }
    }

    /** Busca la cuenta o lanza {@link ResourceNotFoundException}. */
    private Cuenta getCuenta(UUID numeroCuenta) {
        return cuentaRepository.findById(numeroCuenta)
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta", "numeroCuenta", numeroCuenta.toString()));
    }

    /** Convierte la entidad en el DTO de respuesta. */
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
