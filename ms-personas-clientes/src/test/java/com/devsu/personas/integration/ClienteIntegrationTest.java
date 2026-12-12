package com.devsu.personas.integration;

import com.devsu.personas.dto.ClienteRequestDTO;
import com.devsu.personas.dto.ClienteResponseDTO;
import com.devsu.personas.messaging.ClienteEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.cloud.stream.defaultBinder=rabbit",
                "spring.rabbitmq.host=localhost",
                "spring.cloud.stream.bindings.clienteCreado-out-0.binder=rabbit",
                "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration"
        }
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class ClienteIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @MockBean
    private ClienteEventPublisher clienteEventPublisher;

    @BeforeEach
    void configurarHttpFactory() {
        // Configurar HttpComponentsClientHttpRequestFactory para soportar PATCH
        restTemplate.getRestTemplate().setRequestFactory(new HttpComponentsClientHttpRequestFactory());
    }

    private ClienteRequestDTO buildRequest(String identificacion, String nombre, Boolean estado) {
        ClienteRequestDTO dto = new ClienteRequestDTO();
        dto.setIdentificacion(identificacion);
        dto.setNombre(nombre);
        dto.setGenero("M");
        dto.setEdad(30);
        dto.setDireccion("Av. Principal 100");
        dto.setTelefono("0991234567");
        dto.setContrasena("pass1234");
        dto.setEstado(estado);
        return dto;
    }

    private ResponseEntity<ClienteResponseDTO> crearCliente(String identificacion) {
        return restTemplate.postForEntity("/clientes", buildRequest(identificacion, "Juan Perez", true), ClienteResponseDTO.class);
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    /**
     * 1. POST /clientes → 201 + clienteId UUID en respuesta
     */
    @Test
    void crearCliente_devuelve201_conClienteIdUUID() {
        ResponseEntity<ClienteResponseDTO> response = crearCliente("1234567890");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getClienteId()).isInstanceOf(UUID.class);
        assertThat(response.getBody().getIdentificacion()).isEqualTo("1234567890");
    }

    /**
     * 2. POST /clientes duplicado (misma identificacion) → 400
     */
    @Test
    void crearClienteDuplicado_devuelve400() {
        crearCliente("9876543210");

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/clientes", buildRequest("9876543210", "Otro Usuario", true), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * 3. POST /clientes con campos inválidos (nombre vacío, estado null) → 400
     */
    @Test
    void crearClienteConDatosInvalidos_devuelve400() {
        ClienteRequestDTO invalido = buildRequest("111222333", "", null);
        invalido.setNombre("");
        invalido.setEstado(null);

        ResponseEntity<Map> response = restTemplate.postForEntity("/clientes", invalido, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * 4. GET /clientes → 200 + lista
     */
    @Test
    void listarClientes_devuelve200() {
        crearCliente("5551112222");

        ResponseEntity<List<ClienteResponseDTO>> response = restTemplate.exchange(
                "/clientes", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<ClienteResponseDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotEmpty();
    }

    /**
     * 5. GET /clientes/{clienteId} existente → 200
     */
    @Test
    void buscarClientePorId_existente_devuelve200() {
        ResponseEntity<ClienteResponseDTO> created = crearCliente("7778889990");
        UUID clienteId = created.getBody().getClienteId();

        ResponseEntity<ClienteResponseDTO> response = restTemplate.getForEntity(
                "/clientes/" + clienteId, ClienteResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getClienteId()).isEqualTo(clienteId);
    }

    /**
     * 6. GET /clientes/{clienteId} inexistente → 404
     */
    @Test
    void buscarClientePorId_inexistente_devuelve404() {
        ResponseEntity<Map> response = restTemplate.getForEntity(
                "/clientes/" + UUID.randomUUID(), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /**
     * 7. PUT /clientes/{clienteId} → 200 actualizado
     */
    @Test
    void actualizarCliente_devuelve200() {
        ResponseEntity<ClienteResponseDTO> created = crearCliente("3334445550");
        UUID clienteId = created.getBody().getClienteId();

        ClienteRequestDTO actualizacion = buildRequest("3334445550", "Juan Actualizado", true);
        HttpEntity<ClienteRequestDTO> entity = new HttpEntity<>(actualizacion);

        ResponseEntity<ClienteResponseDTO> response = restTemplate.exchange(
                "/clientes/" + clienteId, HttpMethod.PUT, entity, ClienteResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getNombre()).isEqualTo("Juan Actualizado");
    }

    /**
     * 8. PATCH /clientes/{clienteId} solo estado → 200
     */
    @Test
    void actualizarParcialCliente_soloEstado_devuelve200() {
        ResponseEntity<ClienteResponseDTO> created = crearCliente("6667778880");
        UUID clienteId = created.getBody().getClienteId();

        ClienteRequestDTO patch = new ClienteRequestDTO();
        patch.setEstado(false);
        HttpEntity<ClienteRequestDTO> entity = new HttpEntity<>(patch);

        ResponseEntity<ClienteResponseDTO> response = restTemplate.exchange(
                "/clientes/" + clienteId, HttpMethod.PATCH, entity, ClienteResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getEstado()).isFalse();
    }

    /**
     * 9. DELETE /clientes/{clienteId} → 204
     */
    @Test
    void eliminarCliente_devuelve204() {
        ResponseEntity<ClienteResponseDTO> created = crearCliente("9990001110");
        UUID clienteId = created.getBody().getClienteId();

        ResponseEntity<Void> response = restTemplate.exchange(
                "/clientes/" + clienteId, HttpMethod.DELETE, null, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    /**
     * 10. DELETE /clientes/{clienteId} inexistente → 404
     */
    @Test
    void eliminarCliente_inexistente_devuelve404() {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/clientes/" + UUID.randomUUID(), HttpMethod.DELETE, null, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
