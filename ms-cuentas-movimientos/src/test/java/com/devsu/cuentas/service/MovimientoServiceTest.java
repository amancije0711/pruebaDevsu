package com.devsu.cuentas.service;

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
import com.devsu.cuentas.service.impl.MovimientoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MovimientoService - Pruebas Unitarias")
class MovimientoServiceTest {

    @Mock private MovimientoRepository movimientoRepository;
    @Mock private CuentaRepository cuentaRepository;
    @Mock private ClienteValidationService clienteValidationService;

    @InjectMocks
    private MovimientoServiceImpl movimientoService;

    private Cuenta cuentaActiva;
    private UUID cuentaUUID;
    private UUID clienteUUID;

    @BeforeEach
    void setUp() {
        cuentaUUID  = UUID.randomUUID();
        clienteUUID = UUID.randomUUID();

        cuentaActiva = new Cuenta();
        cuentaActiva.setTipoCuenta("Ahorro");
        cuentaActiva.setSaldoInicial(new BigDecimal("500.00"));
        cuentaActiva.setSaldoDisponible(new BigDecimal("500.00"));
        cuentaActiva.setEstado(true);
        cuentaActiva.setClienteId(clienteUUID);
        try {
            var field = Cuenta.class.getDeclaredField("numeroCuenta");
            field.setAccessible(true);
            field.set(cuentaActiva, cuentaUUID);
        } catch (Exception ignored) {}

        // El cliente está activo por defecto en todos los tests unitarios
        lenient().when(clienteValidationService.clienteInactivo(clienteUUID)).thenReturn(false);
    }

    @Test
    @DisplayName("Cliente inhabilitado no puede depositar ni retirar y la cuenta no cambia")
    void crear_clienteInactivo_rechazaSinModificarCuenta() {
        when(clienteValidationService.clienteInactivo(clienteUUID)).thenReturn(true);
        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));

        for (String tipo : List.of("DEPOSITO", "RETIRO")) {
            MovimientoRequestDTO dto = new MovimientoRequestDTO(
                    LocalDate.now(), tipo, new BigDecimal("50.00"), cuentaUUID);

            assertThatThrownBy(() -> movimientoService.crear(dto))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("inhabilitado");
        }

        assertThat(cuentaActiva.getEstado()).isTrue();
        assertThat(cuentaActiva.getSaldoDisponible()).isEqualByComparingTo("500.00");
        verify(cuentaRepository, never()).save(any());
        verify(movimientoRepository, never()).save(any());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Movimiento buildMovimiento(String tipo, BigDecimal valor, BigDecimal saldo) {
        Movimiento m = new Movimiento();
        try {
            var field = Movimiento.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(m, UUID.randomUUID());
        } catch (Exception ignored) {}
        m.setFecha(LocalDate.now());
        m.setTipoMovimiento(tipo);
        m.setValor(valor);
        m.setSaldo(saldo);
        m.setCuenta(cuentaActiva);
        return m;
    }

    // ── DEPÓSITO ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Depósito válido incrementa el saldo y persiste el movimiento")
    void crear_deposito_actualizaSaldoYPersiste() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("200.00"), cuentaUUID);
        Movimiento guardado = buildMovimiento("DEPOSITO", new BigDecimal("200.00"), new BigDecimal("700.00"));

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(cuentaRepository.save(any())).thenReturn(cuentaActiva);
        when(movimientoRepository.save(any())).thenReturn(guardado);

        MovimientoResponseDTO result = movimientoService.crear(dto);

        assertThat(result.getSaldo()).isEqualByComparingTo("700.00");
        assertThat(result.getId()).isInstanceOf(UUID.class);
        assertThat(cuentaActiva.getSaldoDisponible()).isEqualByComparingTo("700.00");
        verify(cuentaRepository).save(cuentaActiva);
        verify(movimientoRepository).save(any(Movimiento.class));
    }

    // ── RETIRO VÁLIDO ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Retiro con saldo suficiente decrementa el saldo")
    void crear_retiroValido_actualizaSaldo() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "RETIRO", new BigDecimal("100.00"), cuentaUUID);
        Movimiento guardado = buildMovimiento("RETIRO", new BigDecimal("-100.00"), new BigDecimal("400.00"));

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(cuentaRepository.save(any())).thenReturn(cuentaActiva);
        when(movimientoRepository.save(any())).thenReturn(guardado);

        MovimientoResponseDTO result = movimientoService.crear(dto);

        assertThat(result.getSaldo()).isEqualByComparingTo("400.00");
        assertThat(result.getValor()).isEqualByComparingTo("-100.00");
    }

    // ── RETIRO INSUFICIENTE (F3) ───────────────────────────────────────────────

    @Test
    @DisplayName("Retiro mayor al saldo lanza SaldoInsuficienteException (F3)")
    void crear_retiroSinSaldo_lanzaSaldoInsuficienteException() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "RETIRO", new BigDecimal("600.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));

        assertThatThrownBy(() -> movimientoService.crear(dto))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo no disponible");

        verify(cuentaRepository, never()).save(any());
        verify(movimientoRepository, never()).save(any());
    }

    // ── CUENTA INACTIVA ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Movimiento sobre cuenta inactiva lanza BusinessException")
    void crear_cuentaInactiva_lanzaBusinessException() {
        cuentaActiva.setEstado(false);
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("100.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));

        assertThatThrownBy(() -> movimientoService.crear(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("inactiva");
    }

    // ── CUENTA NO ENCONTRADA ──────────────────────────────────────────────────

    @Test
    @DisplayName("Movimiento sobre cuenta inexistente lanza ResourceNotFoundException")
    void crear_cuentaInexistente_lanzaNotFoundException() {
        UUID uuid = UUID.randomUUID();
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("100.00"), uuid);

        when(cuentaRepository.findByIdForUpdate(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movimientoService.crear(dto))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── TIPO INVÁLIDO ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Tipo de movimiento inválido lanza BusinessException")
    void crear_tipoInvalido_lanzaBusinessException() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "TRANSFERENCIA", new BigDecimal("100.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));

        assertThatThrownBy(() -> movimientoService.crear(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("TRANSFERENCIA");
    }

    // ── REPORTE (F4) ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Reporte retorna lista correcta con UUID como tipos fuertes")
    void generarReporte_retornaListaCorrecta() {
        Movimiento m = buildMovimiento("DEPOSITO", new BigDecimal("500.00"), new BigDecimal("1000.00"));
        m.setFecha(LocalDate.of(2024, 1, 10));

        when(movimientoRepository.findReporte(
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2024, 1, 31),
                clienteUUID
        )).thenReturn(List.of(m));
        when(clienteValidationService.getNombreCliente(clienteUUID)).thenReturn("Jose Lema");

        List<ReporteDTO> reporte = movimientoService.generarReporte(
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31), clienteUUID);

        assertThat(reporte).hasSize(1);
        assertThat(reporte.get(0).getCliente()).isEqualTo("Jose Lema");
        assertThat(reporte.get(0).getSaldoDisponible()).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("Reporte sin movimientos retorna lista vacía")
    void generarReporte_sinMovimientos_retornaVacio() {
        when(movimientoRepository.findReporte(any(), any(), any())).thenReturn(List.of());

        List<ReporteDTO> reporte = movimientoService.generarReporte(
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31), UUID.randomUUID());

        assertThat(reporte).isEmpty();
    }

    // ── CONCURRENCIA ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("El movimiento lee la cuenta con bloqueo pesimista")
    void crear_usaLecturaConBloqueo() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("10.00"), cuentaUUID);
        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(movimientoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        movimientoService.crear(dto);

        verify(cuentaRepository).findByIdForUpdate(cuentaUUID);
        verify(cuentaRepository, never()).findById(any());
    }

    // ── IDEMPOTENCIA ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Una clave nueva registra el movimiento y guarda la clave")
    void crear_claveNueva_guardaMovimientoConClave() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("10.00"), cuentaUUID);
        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(movimientoRepository.findByIdempotencyKey("clave-1")).thenReturn(Optional.empty());
        when(movimientoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MovimientoResultado resultado = movimientoService.crear(dto, "  clave-1  ");

        assertThat(resultado.repetido()).isFalse();
        verify(movimientoRepository).save(argThat(m -> "clave-1".equals(m.getIdempotencyKey())));
        assertThat(cuentaActiva.getSaldoDisponible()).isEqualByComparingTo("510.00");
    }

    @Test
    @DisplayName("Una clave repetida con los mismos datos devuelve el original sin volver a aplicarlo")
    void crear_claveRepetida_devuelveOriginalSinAplicar() {
        LocalDate fecha = LocalDate.of(2024, 1, 10);
        Movimiento original = buildMovimiento("RETIRO", new BigDecimal("-100.00"), new BigDecimal("400.00"));
        original.setFecha(fecha);
        original.setIdempotencyKey("clave-1");
        MovimientoRequestDTO dto = new MovimientoRequestDTO(fecha, "retiro", new BigDecimal("100.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(movimientoRepository.findByIdempotencyKey("clave-1")).thenReturn(Optional.of(original));

        MovimientoResultado resultado = movimientoService.crear(dto, "clave-1");

        assertThat(resultado.repetido()).isTrue();
        assertThat(resultado.movimiento().getId()).isEqualTo(original.getId());
        assertThat(cuentaActiva.getSaldoDisponible()).isEqualByComparingTo("500.00");
        verify(cuentaRepository, never()).save(any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una clave repetida devuelve el original aunque el cliente se haya inhabilitado después")
    void crear_claveRepetida_clienteInactivo_devuelveOriginal() {
        LocalDate fecha = LocalDate.of(2024, 1, 10);
        Movimiento original = buildMovimiento("DEPOSITO", new BigDecimal("50.00"), new BigDecimal("550.00"));
        original.setFecha(fecha);
        MovimientoRequestDTO dto = new MovimientoRequestDTO(fecha, "DEPOSITO", new BigDecimal("50.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(movimientoRepository.findByIdempotencyKey("clave-1")).thenReturn(Optional.of(original));

        MovimientoResultado resultado = movimientoService.crear(dto, "clave-1");

        assertThat(resultado.repetido()).isTrue();
        verify(clienteValidationService, never()).clienteInactivo(any());
    }

    @Test
    @DisplayName("Una clave repetida con datos distintos lanza IdempotencyConflictException")
    void crear_claveRepetidaConOtrosDatos_lanzaConflicto() {
        LocalDate fecha = LocalDate.of(2024, 1, 10);
        Movimiento original = buildMovimiento("RETIRO", new BigDecimal("-100.00"), new BigDecimal("400.00"));
        original.setFecha(fecha);
        MovimientoRequestDTO dto = new MovimientoRequestDTO(fecha, "RETIRO", new BigDecimal("200.00"), cuentaUUID);

        when(cuentaRepository.findByIdForUpdate(cuentaUUID)).thenReturn(Optional.of(cuentaActiva));
        when(movimientoRepository.findByIdempotencyKey("clave-1")).thenReturn(Optional.of(original));

        assertThatThrownBy(() -> movimientoService.crear(dto, "clave-1"))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("clave-1");
        verify(cuentaRepository, never()).save(any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una clave vacía o demasiado larga se rechaza antes de tocar la cuenta")
    void crear_claveInvalida_lanzaBusinessException() {
        MovimientoRequestDTO dto = new MovimientoRequestDTO(
                LocalDate.now(), "DEPOSITO", new BigDecimal("10.00"), cuentaUUID);

        assertThatThrownBy(() -> movimientoService.crear(dto, "   "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("vacío");
        assertThatThrownBy(() -> movimientoService.crear(dto, "x".repeat(101)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("100");
        verify(cuentaRepository, never()).findByIdForUpdate(any());
    }
}
