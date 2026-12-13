package com.devsu.cuentas.integration;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.messaging.ClienteEventConsumer;
import com.devsu.cuentas.service.ClienteValidationService;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.autoconfigure.exclude=" +
                        "org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration," +
                        "org.springframework.cloud.stream.config.BindingServiceConfiguration," +
                        "org.springframework.cloud.stream.function.FunctionConfiguration"
        }
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class CuentaIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ClienteValidationService clienteValidationService;

    @MockBean
    private ClienteEventConsumer clienteEventConsumer;

    private UUID clienteId;

    @BeforeEach
    void setUp() {
        restTemplate.getRestTemplate().setRequestFactory(new HttpComponentsClientHttpRequestFactory());
        clienteId = UUID.randomUUID();
        clienteValidationService.registrarCliente(clienteId, "Cliente Test");
    }

    private CuentaRequestDTO buildRequest(UUID cid, BigDecimal saldoInicial) {
        CuentaRequestDTO dto = new CuentaRequestDTO();
        dto.setTipoCuenta("AHORRO");
        dto.setSaldoInicial(saldoInicial);
        dto.setEstado(true);
        dto.setClienteId(cid);
        return dto;
    }

    private ResponseEntity<CuentaResponseDTO> crearCuenta() {
        return restTemplate.postForEntity("/cuentas", buildRequest(clienteId, new BigDecimal("500.00")), CuentaResponseDTO.class);
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    /**
     * 1. POST /cuentas con clienteId válido → 201 + numeroCuenta UUID
     */
    @Test
    void crearCuenta_clienteValido_devuelve201() {
        ResponseEntity<CuentaResponseDTO> response = crearCuenta();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getNumeroCuenta()).isInstanceOf(UUID.class);
        assertThat(response.getBody().getClienteId()).isEqualTo(clienteId);
    }

    /**
     * 2. POST /cuentas con clienteId no registrado → 400
     */
    @Test
    void crearCuenta_clienteNoRegistrado_devuelve400() {
        UUID desconocido = UUID.randomUUID();
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/cuentas", buildRequest(desconocido, new BigDecimal("100.00")), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * 3. POST /cuentas con saldoInicial negativo → 400
     */
    @Test
    void crearCuenta_saldoNegativo_devuelve400() {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/cuentas", buildRequest(clienteId, new BigDecimal("-50.00")), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * 4. GET /cuentas → 200
     */
    @Test
    void listarCuentas_devuelve200() {
        crearCuenta();

        ResponseEntity<List<CuentaResponseDTO>> response = restTemplate.exchange(
                "/cuentas", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<CuentaResponseDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotEmpty();
    }

    /**
     * 5. GET /cuentas/{numeroCuenta} existente → 200
     */
    @Test
    void buscarCuenta_existente_devuelve200() {
        ResponseEntity<CuentaResponseDTO> created = crearCuenta();
        UUID numeroCuenta = created.getBody().getNumeroCuenta();

        ResponseEntity<CuentaResponseDTO> response = restTemplate.getForEntity(
                "/cuentas/" + numeroCuenta, CuentaResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getNumeroCuenta()).isEqualTo(numeroCuenta);
    }

    /**
     * 6. GET /cuentas/{numeroCuenta} inexistente → 404
     */
    @Test
    void buscarCuenta_inexistente_devuelve404() {
        ResponseEntity<Map> response = restTemplate.getForEntity(
                "/cuentas/" + UUID.randomUUID(), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /**
     * 7. PATCH /cuentas/{numeroCuenta} → 200
     */
    @Test
    void actualizarParcialCuenta_devuelve200() {
        ResponseEntity<CuentaResponseDTO> created = crearCuenta();
        UUID numeroCuenta = created.getBody().getNumeroCuenta();

        CuentaRequestDTO patch = new CuentaRequestDTO();
        patch.setEstado(false);
        HttpEntity<CuentaRequestDTO> entity = new HttpEntity<>(patch);

        ResponseEntity<CuentaResponseDTO> response = restTemplate.exchange(
                "/cuentas/" + numeroCuenta, HttpMethod.PATCH, entity, CuentaResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getEstado()).isFalse();
    }

    /**
     * 8. DELETE /cuentas/{numeroCuenta} → 204
     */
    @Test
    void eliminarCuenta_devuelve204() {
        ResponseEntity<CuentaResponseDTO> created = crearCuenta();
        UUID numeroCuenta = created.getBody().getNumeroCuenta();

        ResponseEntity<Void> response = restTemplate.exchange(
                "/cuentas/" + numeroCuenta, HttpMethod.DELETE, null, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    // ── Integridad y validaciones en PATCH ────────────────────────────────────

    /**
     * 9. PATCH /cuentas/{numeroCuenta} a un clienteId no registrado → 400 y la cuenta no cambia
     */
    @Test
    void actualizarParcial_clienteNoRegistrado_devuelve400_sinCambios() {
        UUID numeroCuenta = crearCuenta().getBody().getNumeroCuenta();
        UUID desconocido = UUID.randomUUID();

        ResponseEntity<Map> response = restTemplate.exchange("/cuentas/" + numeroCuenta, HttpMethod.PATCH,
                new HttpEntity<>(Map.of("clienteId", desconocido.toString())), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("error").toString()).contains(desconocido.toString());
        CuentaResponseDTO actual = restTemplate.getForEntity("/cuentas/" + numeroCuenta, CuentaResponseDTO.class).getBody();
        assertThat(actual.getClienteId()).isEqualTo(clienteId);
    }

    /**
     * 10. PATCH /cuentas/{numeroCuenta} a otro cliente registrado → 200
     */
    @Test
    void actualizarParcial_clienteRegistrado_devuelve200() {
        UUID numeroCuenta = crearCuenta().getBody().getNumeroCuenta();
        UUID otroCliente = UUID.randomUUID();
        clienteValidationService.registrarCliente(otroCliente, "Otro Cliente");

        ResponseEntity<CuentaResponseDTO> response = restTemplate.exchange("/cuentas/" + numeroCuenta, HttpMethod.PATCH,
                new HttpEntity<>(Map.of("clienteId", otroCliente.toString())), CuentaResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getClienteId()).isEqualTo(otroCliente);
    }

    /**
     * 11. PATCH /cuentas/{numeroCuenta} con saldo inicial negativo → 400
     */
    @Test
    void actualizarParcial_saldoInicialNegativo_devuelve400() {
        UUID numeroCuenta = crearCuenta().getBody().getNumeroCuenta();

        ResponseEntity<Map> response = restTemplate.exchange("/cuentas/" + numeroCuenta, HttpMethod.PATCH,
                new HttpEntity<>(Map.of("saldoInicial", -100)), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, ?>) response.getBody().get("details")).containsKey("saldoInicial");
    }
}
