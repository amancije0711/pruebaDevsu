package com.devsu.personas.service;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;

import java.util.List;
import java.util.UUID;

public interface ClienteService {

    ClienteResponseDTO crear(ClienteRequestDTO dto);

    List<ClienteResponseDTO> listarTodos();

    ClienteResponseDTO buscarPorClienteId(UUID clienteId);

    ClienteResponseDTO actualizar(UUID clienteId, ClienteRequestDTO dto);

    ClienteResponseDTO actualizarParcial(UUID clienteId, ClienteRequestDTO dto);

    void eliminar(UUID clienteId);
}
