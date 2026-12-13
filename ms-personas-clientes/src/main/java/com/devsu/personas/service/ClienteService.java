package com.devsu.personas.service;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;

import java.util.List;
import java.util.UUID;

/**
 * Operaciones CRUD sobre los clientes.
 */
public interface ClienteService {

    /**
     * Crea un cliente, guarda la contraseña cifrada y publica el evento de
     * creación para ms-cuentas-movimientos.
     *
     * @param dto datos del cliente
     * @return el cliente creado, con el {@code clienteId} generado
     * @throws com.devsu.personas.exception.BusinessException si ya existe un cliente con esa identificación
     */
    ClienteResponseDTO crear(ClienteRequestDTO dto);

    /**
     * Lista todos los clientes.
     *
     * @return los clientes; lista vacía si no hay ninguno
     */
    List<ClienteResponseDTO> listarTodos();

    /**
     * Busca un cliente por su identificador.
     *
     * @param clienteId identificador del cliente
     * @return el cliente encontrado
     * @throws com.devsu.personas.exception.ResourceNotFoundException si no existe
     */
    ClienteResponseDTO buscarPorClienteId(UUID clienteId);

    /**
     * Reemplaza los datos de un cliente y publica su estado para ms-cuentas-movimientos.
     *
     * @param clienteId identificador del cliente
     * @param dto       datos nuevos, todos obligatorios
     * @return el cliente actualizado
     * @throws com.devsu.personas.exception.ResourceNotFoundException si no existe
     */
    ClienteResponseDTO actualizar(UUID clienteId, ClienteRequestDTO dto);

    /**
     * Actualiza solo los campos que vienen con valor. Si se envía el estado,
     * lo publica para ms-cuentas-movimientos.
     *
     * @param clienteId identificador del cliente
     * @param dto       campos a cambiar; los {@code null} se ignoran
     * @return el cliente actualizado
     * @throws com.devsu.personas.exception.ResourceNotFoundException si no existe
     */
    ClienteResponseDTO actualizarParcial(UUID clienteId, ClienteRequestDTO dto);

    /**
     * Elimina un cliente.
     *
     * @param clienteId identificador del cliente
     * @throws com.devsu.personas.exception.ResourceNotFoundException si no existe
     */
    void eliminar(UUID clienteId);
}
