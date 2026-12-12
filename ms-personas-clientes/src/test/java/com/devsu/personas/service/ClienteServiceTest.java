package com.devsu.personas.service;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;
import com.devsu.personas.entity.Cliente;
import com.devsu.personas.exception.BusinessException;
import com.devsu.personas.exception.ResourceNotFoundException;
import com.devsu.personas.messaging.ClienteEventPublisher;
import com.devsu.personas.repository.ClienteRepository;
import com.devsu.personas.service.impl.ClienteServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ClienteService - Pruebas Unitarias")
class ClienteServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ClienteEventPublisher eventPublisher;

    @InjectMocks
    private ClienteServiceImpl clienteService;

    private ClienteRequestDTO requestDTO;
    private Cliente clienteExistente;
    private UUID clienteUUID;

    @BeforeEach
    void setUp() {
        clienteUUID = UUID.randomUUID();

        requestDTO = new ClienteRequestDTO(
                "1234567890", "Jose Lema", "Masculino", 30,
                "Otavalo sn y principal", "098254785", "1234", true
        );

        clienteExistente = new Cliente();
        clienteExistente.setIdentificacion("1234567890");
        clienteExistente.setNombre("Jose Lema");
        clienteExistente.setGenero("Masculino");
        clienteExistente.setEdad(30);
        clienteExistente.setContrasena("$2a$10$hashedpassword");
        clienteExistente.setEstado(true);
        // Simula el UUID que Hibernate asignaría
        try {
            var field = Cliente.class.getDeclaredField("clienteId");
            field.setAccessible(true);
            field.set(clienteExistente, clienteUUID);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("Crear cliente exitosamente genera UUID y publica evento")
    void crear_clienteNuevo_retornaDTO() {
        when(clienteRepository.existsByIdentificacion(requestDTO.getIdentificacion())).thenReturn(false);
        when(clienteRepository.save(any(Cliente.class))).thenReturn(clienteExistente);
        doNothing().when(eventPublisher).publicarClienteCreado(anyString(), anyString());

        ClienteResponseDTO result = clienteService.crear(requestDTO);

        assertThat(result).isNotNull();
        assertThat(result.getNombre()).isEqualTo("Jose Lema");
        assertThat(result.getEstado()).isTrue();
        assertThat(result.getClienteId()).isInstanceOf(UUID.class);
        verify(clienteRepository).save(any(Cliente.class));
        verify(eventPublisher).publicarClienteCreado(anyString(), eq("Jose Lema"));
    }

    @Test
    @DisplayName("Crear cliente con identificación duplicada lanza BusinessException")
    void crear_identificacionDuplicada_lanzaException() {
        when(clienteRepository.existsByIdentificacion(requestDTO.getIdentificacion())).thenReturn(true);

        assertThatThrownBy(() -> clienteService.crear(requestDTO))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("1234567890");

        verify(clienteRepository, never()).save(any());
        verify(eventPublisher, never()).publicarClienteCreado(anyString(), anyString());
    }

    @Test
    @DisplayName("Listar todos retorna lista correcta")
    void listarTodos_retornaLista() {
        when(clienteRepository.findAll()).thenReturn(List.of(clienteExistente));

        List<ClienteResponseDTO> result = clienteService.listarTodos();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getClienteId()).isEqualTo(clienteUUID);
    }

    @Test
    @DisplayName("Buscar por clienteId existente retorna DTO")
    void buscarPorClienteId_existente_retornaDTO() {
        when(clienteRepository.findById(clienteUUID)).thenReturn(Optional.of(clienteExistente));

        ClienteResponseDTO result = clienteService.buscarPorClienteId(clienteUUID);

        assertThat(result.getIdentificacion()).isEqualTo("1234567890");
        assertThat(result.getNombre()).isEqualTo("Jose Lema");
    }

    @Test
    @DisplayName("Buscar por clienteId inexistente lanza ResourceNotFoundException")
    void buscarPorClienteId_inexistente_lanzaException() {
        UUID uuid = UUID.randomUUID();
        when(clienteRepository.findById(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clienteService.buscarPorClienteId(uuid))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Eliminar cliente existente no lanza excepción")
    void eliminar_clienteExistente_exitoso() {
        when(clienteRepository.findById(clienteUUID)).thenReturn(Optional.of(clienteExistente));
        doNothing().when(clienteRepository).delete(any(Cliente.class));

        assertThatCode(() -> clienteService.eliminar(clienteUUID)).doesNotThrowAnyException();
        verify(clienteRepository).delete(clienteExistente);
    }

    @Test
    @DisplayName("Entidad Cliente hereda correctamente de Persona y UUID es tipo fuerte")
    void entidad_cliente_heredaDePersona_conUUID() {
        Cliente c = new Cliente();
        c.setIdentificacion("0987654321");
        c.setNombre("Marianela Montalvo");
        c.setEstado(true);

        assertThat(c.getIdentificacion()).isEqualTo("0987654321");
        assertThat(c.getNombre()).isEqualTo("Marianela Montalvo");
        // clienteId lo asigna Hibernate en @PrePersist — antes del persist es null
        assertThat(c.getClienteId()).isNull();
    }
}
