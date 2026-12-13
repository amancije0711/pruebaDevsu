package com.devsu.personas.service.impl;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;
import com.devsu.personas.entity.Cliente;
import com.devsu.personas.exception.BusinessException;
import com.devsu.personas.exception.ResourceNotFoundException;
import com.devsu.personas.messaging.ClienteEventPublisher;
import com.devsu.personas.repository.ClienteRepository;
import com.devsu.personas.service.ClienteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementación de {@link ClienteService}.
 *
 * <p>Las contraseñas se guardan con BCrypt. Los cambios que afectan a
 * ms-cuentas-movimientos (creación y estado del cliente) se publican con
 * {@link ClienteEventPublisher}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClienteServiceImpl implements ClienteService {

    private final ClienteRepository clienteRepository;
    private final ClienteEventPublisher eventPublisher;

    /** {@inheritDoc} */
    @Override
    @Transactional
    public ClienteResponseDTO crear(ClienteRequestDTO dto) {
        if (clienteRepository.existsByIdentificacion(dto.getIdentificacion())) {
            throw new BusinessException("Ya existe un cliente con identificación: " + dto.getIdentificacion());
        }

        Cliente cliente = new Cliente(
                dto.getIdentificacion(),
                dto.getNombre(),
                dto.getGenero(),
                dto.getEdad(),
                dto.getDireccion(),
                dto.getTelefono(),
                hashPassword(dto.getContrasena()),
                dto.getEstado()
        );

        Cliente guardado = clienteRepository.save(cliente);
        log.info("Cliente creado con clienteId={}", guardado.getClienteId());

        // Publicar evento asíncrono a MS2 vía RabbitMQ
        eventPublisher.publicarClienteCreado(guardado.getClienteId().toString(), dto.getNombre());

        return toResponseDTO(guardado);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<ClienteResponseDTO> listarTodos() {
        return clienteRepository.findAll()
                .stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public ClienteResponseDTO buscarPorClienteId(UUID clienteId) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente", "clienteId", clienteId.toString()));
        return toResponseDTO(cliente);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public ClienteResponseDTO actualizar(UUID clienteId, ClienteRequestDTO dto) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente", "clienteId", clienteId.toString()));

        cliente.setNombre(dto.getNombre());
        cliente.setGenero(dto.getGenero());
        cliente.setEdad(dto.getEdad());
        cliente.setDireccion(dto.getDireccion());
        cliente.setTelefono(dto.getTelefono());
        cliente.setContrasena(hashPassword(dto.getContrasena()));
        cliente.setEstado(dto.getEstado());
        // Notificar a MS2 el nuevo estado
        eventPublisher.publicarEstadoCliente(cliente.getClienteId().toString(), dto.getEstado());

        return toResponseDTO(clienteRepository.save(cliente));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public ClienteResponseDTO actualizarParcial(UUID clienteId, ClienteRequestDTO dto) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente", "clienteId", clienteId.toString()));

        if (dto.getNombre() != null)     cliente.setNombre(dto.getNombre());
        if (dto.getGenero() != null)     cliente.setGenero(dto.getGenero());
        if (dto.getEdad() != null)       cliente.setEdad(dto.getEdad());
        if (dto.getDireccion() != null)  cliente.setDireccion(dto.getDireccion());
        if (dto.getTelefono() != null)   cliente.setTelefono(dto.getTelefono());
        if (dto.getContrasena() != null) cliente.setContrasena(hashPassword(dto.getContrasena()));
        if (dto.getEstado() != null) {
            cliente.setEstado(dto.getEstado());
            // Notificar a MS2 el nuevo estado del cliente
            eventPublisher.publicarEstadoCliente(cliente.getClienteId().toString(), dto.getEstado());
        }

        return toResponseDTO(clienteRepository.save(cliente));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void eliminar(UUID clienteId) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente", "clienteId", clienteId.toString()));
        clienteRepository.delete(cliente);
        log.info("Cliente eliminado con clienteId={}", clienteId);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Cifra la contraseña con BCrypt. */
    private String hashPassword(String rawPassword) {
        return new BCryptPasswordEncoder().encode(rawPassword);
    }

    /** Convierte la entidad en el DTO de respuesta; nunca incluye la contraseña. */
    private ClienteResponseDTO toResponseDTO(Cliente c) {
        return new ClienteResponseDTO(
                c.getClienteId(),
                c.getIdentificacion(),
                c.getNombre(),
                c.getGenero(),
                c.getEdad(),
                c.getDireccion(),
                c.getTelefono(),
                c.getEstado()
        );
    }
}
