package com.devsu.cuentas.service;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.entity.Cuenta;
import com.devsu.cuentas.exception.BusinessException;
import com.devsu.cuentas.exception.ResourceNotFoundException;
import com.devsu.cuentas.repository.CuentaRepository;
import com.devsu.cuentas.service.impl.CuentaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CuentaService - Pruebas Unitarias")
class CuentaServiceTest {

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private ClienteValidationService clienteValidationService;

    @InjectMocks
    private CuentaServiceImpl cuentaService;

    private CuentaRequestDTO requestDTO;
    private Cuenta cuentaExistente;
    private UUID cuentaUUID;
    private UUID clienteUUID;

    @BeforeEach
    void setUp() {
        cuentaUUID  = UUID.randomUUID();
        clienteUUID = UUID.randomUUID();

        requestDTO = new CuentaRequestDTO("Ahorro", new BigDecimal("500.00"), true, clienteUUID);

        cuentaExistente = new Cuenta();
        cuentaExistente.setTipoCuenta("Ahorro");
        cuentaExistente.setSaldoInicial(new BigDecimal("500.00"));
        cuentaExistente.setSaldoDisponible(new BigDecimal("500.00"));
        cuentaExistente.setEstado(true);
        cuentaExistente.setClienteId(clienteUUID);
        try {
            var field = Cuenta.class.getDeclaredField("numeroCuenta");
            field.setAccessible(true);
            field.set(cuentaExistente, cuentaUUID);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("Crear cuenta con cliente registrado genera UUID y retorna DTO")
    void crear_clienteRegistrado_retornaDTO() {
        when(clienteValidationService.clienteExiste(clienteUUID)).thenReturn(true);
        when(cuentaRepository.save(any())).thenReturn(cuentaExistente);

        CuentaResponseDTO result = cuentaService.crear(requestDTO);

        assertThat(result.getNumeroCuenta()).isNotNull();
        assertThat(result.getNumeroCuenta()).isInstanceOf(UUID.class);
        assertThat(result.getSaldoDisponible()).isEqualByComparingTo("500.00");
        verify(cuentaRepository).save(any(Cuenta.class));
    }

    @Test
    @DisplayName("Crear cuenta con cliente no registrado lanza BusinessException")
    void crear_clienteNoRegistrado_lanzaException() {
        when(clienteValidationService.clienteExiste(clienteUUID)).thenReturn(false);

        assertThatThrownBy(() -> cuentaService.crear(requestDTO))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining(clienteUUID.toString());

        verify(cuentaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Buscar cuenta inexistente lanza ResourceNotFoundException")
    void buscar_cuentaInexistente_lanzaNotFoundException() {
        UUID uuid = UUID.randomUUID();
        when(cuentaRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cuentaService.buscarPorNumero(uuid))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Eliminar cuenta existente no lanza excepción")
    void eliminar_cuentaExistente_exitoso() {
        when(cuentaRepository.findById(cuentaUUID)).thenReturn(Optional.of(cuentaExistente));
        doNothing().when(cuentaRepository).delete(any());

        assertThatCode(() -> cuentaService.eliminar(cuentaUUID)).doesNotThrowAnyException();
        verify(cuentaRepository).delete(cuentaExistente);
    }

    @Test
    @DisplayName("Cambiar la cuenta a un cliente no registrado lanza BusinessException")
    void actualizarParcial_clienteNoRegistrado_lanzaException() {
        UUID desconocido = UUID.randomUUID();
        when(cuentaRepository.findById(cuentaUUID)).thenReturn(Optional.of(cuentaExistente));
        when(clienteValidationService.clienteExiste(desconocido)).thenReturn(false);
        CuentaRequestDTO cambio = new CuentaRequestDTO(null, null, null, desconocido);

        assertThatThrownBy(() -> cuentaService.actualizarParcial(cuentaUUID, cambio))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining(desconocido.toString());
        assertThat(cuentaExistente.getClienteId()).isEqualTo(clienteUUID);
        verify(cuentaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualizar con el mismo clienteId no consulta el registro de clientes")
    void actualizar_mismoCliente_noValidaRegistro() {
        when(cuentaRepository.findById(cuentaUUID)).thenReturn(Optional.of(cuentaExistente));
        when(cuentaRepository.save(any())).thenReturn(cuentaExistente);

        cuentaService.actualizar(cuentaUUID, requestDTO);

        verify(clienteValidationService, never()).clienteExiste(any());
    }
}
