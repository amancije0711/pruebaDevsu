package com.devsu.cuentas.service.impl;

import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.MovimientoResultado;
import com.devsu.cuentas.dto.ReporteDTO;
import com.devsu.cuentas.entity.Cuenta;
import com.devsu.cuentas.entity.Movimiento;
import com.devsu.cuentas.exception.BusinessException;
import com.devsu.cuentas.exception.IdempotencyConflictException;
import com.devsu.cuentas.exception.ResourceNotFoundException;
import com.devsu.cuentas.exception.SaldoInsuficienteException;
import com.devsu.cuentas.repository.CuentaRepository;
import com.devsu.cuentas.repository.MovimientoRepository;
import com.devsu.cuentas.service.ClienteValidationService;
import com.devsu.cuentas.service.MovimientoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementación de {@link MovimientoService}.
 *
 * <p>Aplica las reglas de los movimientos: bloqueo de la cuenta durante la
 * operación, idempotencia, estado de la cuenta y del cliente, y saldo suficiente
 * para los retiros (F2 y F3). También arma el reporte de estado de cuenta (F4).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MovimientoServiceImpl implements MovimientoService {

    private final MovimientoRepository movimientoRepository;
    private final CuentaRepository cuentaRepository;
    private final ClienteValidationService clienteValidationService;

    /** Longitud máxima del header {@code Idempotency-Key}; coincide con la columna. */
    static final int IDEMPOTENCY_KEY_MAX_LENGTH = 100;

    /**
     * {@inheritDoc}
     *
     * <p>Orden de las validaciones: formato de la clave, bloqueo de la cuenta,
     * clave repetida, cuenta activa, cliente activo, tipo de movimiento y saldo.
     * La clave repetida se revisa antes que el estado de la cuenta y del cliente,
     * así un reintento devuelve el movimiento original aunque después cambien.</p>
     */
    @Override
    @Transactional
    public MovimientoResultado crear(MovimientoRequestDTO dto, String idempotencyKey) {
        String clave = normalizarClave(idempotencyKey);

        // Bloqueo pesimista: los movimientos sobre la misma cuenta se ejecutan
        // de a uno, y cada uno lee el saldo que dejó el anterior.
        Cuenta cuenta = cuentaRepository.findByIdForUpdate(dto.getNumeroCuenta())
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta", "numeroCuenta", dto.getNumeroCuenta().toString()));

        // Idempotencia: se revisa con la cuenta ya bloqueada, para que dos
        // reintentos simultáneos con la misma clave no creen dos movimientos.
        if (clave != null) {
            Optional<Movimiento> existente = movimientoRepository.findByIdempotencyKey(clave);
            if (existente.isPresent()) {
                Movimiento original = existente.get();
                if (!mismosDatos(original, dto)) {
                    throw new IdempotencyConflictException(clave);
                }
                log.info("Idempotency-Key repetida, se devuelve el movimiento original: key={}, id={}",
                        clave, original.getId());
                return new MovimientoResultado(toResponseDTO(original), true);
            }
        }

        if (!cuenta.getEstado()) {
            throw new BusinessException("La cuenta " + dto.getNumeroCuenta() + " está inactiva.");
        }

        // Un cliente inhabilitado no puede realizar depósitos ni retiros.
        // El estado de la cuenta no se modifica.
        if (clienteValidationService.clienteInactivo(cuenta.getClienteId())) {
            log.warn("Movimiento rechazado: cliente inhabilitado, clienteId={}", cuenta.getClienteId());
            throw new BusinessException("El cliente asociado a la cuenta está inhabilitado.");
        }

        BigDecimal saldoActual = cuenta.getSaldoDisponible();
        // El DTO garantiza un valor mayor que cero; el tipo define el signo
        BigDecimal valor = dto.getValor();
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
        movimiento.setIdempotencyKey(clave);

        Movimiento guardado = movimientoRepository.save(movimiento);
        log.info("Movimiento creado: tipo={}, valor={}, saldoResultante={}, cuenta={}",
                movimiento.getTipoMovimiento(), movimiento.getValor(), saldoResultante, cuenta.getNumeroCuenta());

        return new MovimientoResultado(toResponseDTO(guardado), false);
    }

    /** Devuelve la clave sin espacios, o null si no se envió. */
    private String normalizarClave(String idempotencyKey) {
        if (idempotencyKey == null) {
            return null;
        }
        String clave = idempotencyKey.trim();
        if (clave.isEmpty()) {
            throw new BusinessException("El header Idempotency-Key no puede estar vacío.");
        }
        if (clave.length() > IDEMPOTENCY_KEY_MAX_LENGTH) {
            throw new BusinessException("El header Idempotency-Key no puede superar "
                    + IDEMPOTENCY_KEY_MAX_LENGTH + " caracteres.");
        }
        return clave;
    }

    /** Compara una solicitud repetida con el movimiento que generó la clave. */
    private boolean mismosDatos(Movimiento original, MovimientoRequestDTO dto) {
        return original.getCuenta().getNumeroCuenta().equals(dto.getNumeroCuenta())
                && original.getTipoMovimiento().equalsIgnoreCase(dto.getTipoMovimiento())
                && original.getValor().abs().compareTo(dto.getValor()) == 0
                && original.getFecha().equals(dto.getFecha());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> listarTodos() {
        return movimientoRepository.findAll().stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public MovimientoResponseDTO buscarPorId(UUID id) {
        Movimiento m = movimientoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movimiento", "id", id.toString()));
        return toResponseDTO(m);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResponseDTO> listarPorCuenta(UUID numeroCuenta) {
        return movimientoRepository.findByCuentaNumeroCuenta(numeroCuenta).stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     *
     * <p>El nombre del cliente sale del registro de eventos de MS2. Si MS2 no
     * conoce al cliente, se muestra su {@code clienteId}.</p>
     */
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

    /** Convierte la entidad en el DTO de respuesta. */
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
