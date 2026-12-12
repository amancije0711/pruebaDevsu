package com.devsu.cuentas.service.impl;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.ReporteDTO;
import com.devsu.cuentas.entity.Cuenta;
import com.devsu.cuentas.entity.Movimiento;
import com.devsu.cuentas.exception.BusinessException;
import com.devsu.cuentas.exception.ResourceNotFoundException;
import com.devsu.cuentas.exception.SaldoInsuficienteException;
import com.devsu.cuentas.repository.CuentaRepository;
import com.devsu.cuentas.repository.MovimientoRepository;
import com.devsu.cuentas.service.ClienteValidationService;
import com.devsu.cuentas.service.CuentaService;
import com.devsu.cuentas.service.MovimientoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MovimientoServiceImpl implements MovimientoService {

    private final MovimientoRepository movimientoRepository;
    private final CuentaRepository cuentaRepository;
    private final ClienteValidationService clienteValidationService;
    private final CuentaService cuentaService;

    @Override
    @Transactional
    public MovimientoResponseDTO crear(MovimientoRequestDTO dto) {
        Cuenta cuenta = cuentaRepository.findById(dto.getNumeroCuenta())
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta", "numeroCuenta", dto.getNumeroCuenta().toString()));

        if (!cuenta.getEstado()) {
            throw new BusinessException("La cuenta " + dto.getNumeroCuenta() + " está inactiva.");
        }

        // Verificar estado del cliente en tiempo real
        if (!clienteValidationService.clienteActivo(cuenta.getClienteId())) {
            // Inactivar todas las cuentas del cliente en transacción independiente
            cuentaService.inactivarPorCliente(cuenta.getClienteId());
            log.warn("Cliente inactivo. Cuentas inactivadas para clienteId={}", cuenta.getClienteId());
            throw new BusinessException(
                    "El cliente asociado a la cuenta está inhabilitado. " +
                    "La cuenta ha sido inactivada automáticamente."
            );
        }

        BigDecimal saldoActual = cuenta.getSaldoDisponible();
        BigDecimal valor = dto.getValor().abs();
        BigDecimal saldoResultante;

        switch (dto.getTipoMovimiento().toUpperCase()) {
            case "RETIRO" -> {
                saldoResultante = saldoActual.subtract(valor);
                if (saldoResultante.compareTo(BigDecimal.ZERO) < 0) {
                    throw new SaldoInsuficienteException();
                }
            }
            case "DEPOSITO" -> saldoResultante = saldoActual.add(valor);
            default -> throw new BusinessException(
                    "Tipo de movimiento inválido: '" + dto.getTipoMovimiento() +
                    "'. Use 'DEPOSITO' o 'RETIRO'."
            );
        }

        cuenta.setSaldoDisponible(saldoResultante);
        cuentaRepository.save(cuenta);

        Movimiento movimiento = new Movimiento();
        movimiento.setFecha(dto.getFecha() != null ? dto.getFecha() : LocalDate.now());
        movimiento.setTipoMovimiento(dto.getTipoMovimiento().toUpperCase());
        movimiento.setValor(dto.getTipoMovimiento().equalsIgnoreCase("RETIRO") ? valor.negate() : valor);
        movimiento.setSaldo(saldoResultante);
        movimiento.setCuenta(cuenta);

        Movimiento guardado = movimientoRepository.save(movimiento);
        log.info("Movimiento creado: tipo={}, valor={}, saldoResultante={}, cuenta={}",
                movimiento.getTipoMovimiento(), movimiento.getValor(), saldoResultante, cuenta.getNumeroCuenta());

        return toResponseDTO(guardado);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> listarTodos() {
        return movimientoRepository.findAll().stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public MovimientoResponseDTO buscarPorId(UUID id) {
        Movimiento m = movimientoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movimiento", "id", id.toString()));
        return toResponseDTO(m);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> listarPorCuenta(UUID numeroCuenta) {
        return movimientoRepository.findByCuentaNumeroCuenta(numeroCuenta).stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReporteDTO> generarReporte(LocalDate fechaInicio, LocalDate fechaFin, UUID clienteId) {
        List<Movimiento> movimientos = movimientoRepository.findReporte(fechaInicio, fechaFin, clienteId);

        return movimientos.stream().map(m -> {
            Cuenta c = m.getCuenta();
            String nombreCliente = clienteValidationService.getNombreCliente(clienteId);
            return new ReporteDTO(
                    m.getFecha(),
                    nombreCliente,
                    c.getNumeroCuenta().toString(),
                    c.getTipoCuenta(),
                    c.getSaldoInicial(),
                    c.getEstado(),
                    m.getTipoMovimiento(),
                    m.getValor(),
                    m.getSaldo()
            );
        }).collect(Collectors.toList());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private MovimientoResponseDTO toResponseDTO(Movimiento m) {
        return new MovimientoResponseDTO(
                m.getId(),
                m.getFecha(),
                m.getTipoMovimiento(),
                m.getValor(),
                m.getSaldo(),
                m.getCuenta().getNumeroCuenta()
        );
    }
}
