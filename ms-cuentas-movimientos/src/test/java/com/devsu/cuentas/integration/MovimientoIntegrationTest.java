package com.devsu.cuentas.integration;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
import com.devsu.cuentas.dto.ReporteDTO;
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
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.time.LocalDate;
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
class MovimientoIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ClienteValidationService clienteValidationService;

    @MockBean
    private ClienteEventConsumer clienteEventConsumer;

    private UUID clienteId;
    private UUID numeroCuenta;

    @BeforeEach
    void setUp() {
        // Registrar cliente activo
        clienteId = UUID.randomUUID();
        clienteValidationService.registrarCliente(clienteId, "Cliente Movimiento");

        // Crear cuenta con saldo inicial de 1000
        CuentaRequestDTO cuentaDto = new CuentaRequestDTO();
        cuentaDto.setTipoCuenta("AHORRO");
        cuentaDto.setSaldoInicial(new BigDecimal("1000.00"));
        cuentaDto.setEstado(true);
        cuentaDto.setClienteId(clienteId);

        ResponseEntity<CuentaResponseDTO> cuentaResp = restTemplate.postForEntity(
                "/cuentas", cuentaDto, CuentaResponseDTO.class);
        numeroCuenta = cuentaResp.getBody().getNumeroCuenta();
    }

    private MovimientoRequestDTO buildMovimiento(String tipo, BigDecimal valor, UUID cuenta) {
        MovimientoRequestDTO dto = new MovimientoRequestDTO();
        dto.setFecha(LocalDate.of(2024, 6, 15));
        dto.setTipoMovimiento(tipo);
        dto.setValor(valor);
        dto.setNumeroCuenta(cuenta);
        return dto;
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    /**
     * 1. POST /movimientos DEPOSITO → 201, valor positivo, saldo incrementado
     */
    @Test
    void deposito_devuelve201_valorPositivo_saldoIncrementado() {
        MovimientoRequestDTO req = buildMovimiento("DEPOSITO", new BigDecimal("200.00"), numeroCuenta);

        ResponseEntity<MovimientoResponseDTO> response = restTemplate.postForEntity(
                "/movimientos", req, MovimientoResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getValor()).isPositive();
        // saldo tras depósito = 1000 + 200 = 1200
        assertThat(response.getBody().getSaldo()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    /**
     * 2. POST /movimientos RETIRO válido → 201, valor negativo, saldo decrementado
     */
    @Test
    void retiro_valido_devuelve201_valorNegativo_saldoDecrementado() {
        MovimientoRequestDTO req = buildMovimiento("RETIRO", new BigDecimal("300.00"), numeroCuenta);

        ResponseEntity<MovimientoResponseDTO> response = restTemplate.postForEntity(
                "/movimientos", req, MovimientoResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        // El valor guardado debe ser negativo para RETIRO
        assertThat(response.getBody().getValor()).isNegative();
        // saldo tras retiro = 1000 - 300 = 700
        assertThat(response.getBody().getSaldo()).isEqualByComparingTo(new BigDecimal("700.00"));
    }

    /**
     * 3. POST /movimientos RETIRO con saldo insuficiente → 400 con body {"error":"Saldo no disponible"}
     */
    @Test
    void retiro_saldoInsuficiente_devuelve400() {
        MovimientoRequestDTO req = buildMovimiento("RETIRO", new BigDecimal("5000.00"), numeroCuenta);

        ResponseEntity<Map> response = restTemplate.postForEntity("/movimientos", req, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsKey("error");
        assertThat(response.getBody().get("error").toString()).containsIgnoringCase("Saldo no disponible");
    }

    /**
     * 4. POST /movimientos con numeroCuenta inexistente → 404
     */
    @Test
    void crearMovimiento_cuentaInexistente_devuelve404() {
        MovimientoRequestDTO req = buildMovimiento("DEPOSITO", new BigDecimal("100.00"), UUID.randomUUID());

        ResponseEntity<Map> response = restTemplate.postForEntity("/movimientos", req, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /**
     * 5. POST /movimientos con tipoMovimiento inválido → 400
     */
    @Test
    void crearMovimiento_tipoInvalido_devuelve400() {
        MovimientoRequestDTO req = buildMovimiento("INVALIDO", new BigDecimal("100.00"), numeroCuenta);

        ResponseEntity<Map> response = restTemplate.postForEntity("/movimientos", req, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /**
     * 6. POST /movimientos con cliente inactivo → 400 para depósito y retiro.
     *    La cuenta conserva su estado y su saldo.
     */
    @Test
    void crearMovimiento_clienteInactivo_devuelve400_cuentaSinCambios() {
        clienteValidationService.actualizarEstado(clienteId, false);

        for (String tipo : List.of("DEPOSITO", "RETIRO")) {
            MovimientoRequestDTO req = buildMovimiento(tipo, new BigDecimal("50.00"), numeroCuenta);
            ResponseEntity<Map> response = restTemplate.postForEntity("/movimientos", req, Map.class);

            assertThat(response.getStatusCode()).as(tipo).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().get("error").toString()).as(tipo).contains("inhabilitado");
        }

        ResponseEntity<CuentaResponseDTO> cuentaResp = restTemplate.getForEntity(
                "/cuentas/" + numeroCuenta, CuentaResponseDTO.class);
        assertThat(cuentaResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cuentaResp.getBody().getEstado()).isTrue();
        assertThat(cuentaResp.getBody().getSaldoDisponible()).isEqualByComparingTo("1000.00");
    }

    /**
     * 7. GET /movimientos → 200
     */
    @Test
    void listarMovimientos_devuelve200() {
        restTemplate.postForEntity("/movimientos",
                buildMovimiento("DEPOSITO", new BigDecimal("100.00"), numeroCuenta),
                MovimientoResponseDTO.class);

        ResponseEntity<List<MovimientoResponseDTO>> response = restTemplate.exchange(
                "/movimientos", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<MovimientoResponseDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotEmpty();
    }

    /**
     * 8. GET /movimientos/{id} existente → 200
     */
    @Test
    void buscarMovimientoPorId_existente_devuelve200() {
        ResponseEntity<MovimientoResponseDTO> created = restTemplate.postForEntity("/movimientos",
                buildMovimiento("DEPOSITO", new BigDecimal("150.00"), numeroCuenta),
                MovimientoResponseDTO.class);
        UUID movimientoId = created.getBody().getId();

        ResponseEntity<MovimientoResponseDTO> response = restTemplate.getForEntity(
                "/movimientos/" + movimientoId, MovimientoResponseDTO.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getId()).isEqualTo(movimientoId);
    }

    /**
     * 9. GET /movimientos/{id} inexistente → 404
     */
    @Test
    void buscarMovimientoPorId_inexistente_devuelve404() {
        ResponseEntity<Map> response = restTemplate.getForEntity(
                "/movimientos/" + UUID.randomUUID(), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /**
     * 10. GET /cuentas/{numeroCuenta}/movimientos → 200
     */
    @Test
    void listarMovimientosPorCuenta_devuelve200() {
        restTemplate.postForEntity("/movimientos",
                buildMovimiento("DEPOSITO", new BigDecimal("200.00"), numeroCuenta),
                MovimientoResponseDTO.class);

        ResponseEntity<List<MovimientoResponseDTO>> response = restTemplate.exchange(
                "/cuentas/" + numeroCuenta + "/movimientos", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<MovimientoResponseDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotEmpty();
    }

    /**
     * 11. GET /reportes con rango que contiene movimientos → 200 con campos correctos
     */
    @Test
    void generarReporte_conMovimientos_devuelve200ConCamposCorrectos() {
        restTemplate.postForEntity("/movimientos",
                buildMovimiento("DEPOSITO", new BigDecimal("100.00"), numeroCuenta),
                MovimientoResponseDTO.class);

        ResponseEntity<List<ReporteDTO>> response = restTemplate.exchange(
                "/reportes?fechaInicio=2024-01-01&fechaFin=2024-12-31&clienteId=" + clienteId,
                HttpMethod.GET, null,
                new ParameterizedTypeReference<List<ReporteDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotEmpty();

        ReporteDTO reporte = response.getBody().get(0);
        assertThat(reporte.getFecha()).isNotNull();
        assertThat(reporte.getCliente()).isNotNull();
        assertThat(reporte.getNumeroCuenta()).isNotNull();
        assertThat(reporte.getTipoCuenta()).isNotNull();
        assertThat(reporte.getSaldoInicial()).isNotNull();
        assertThat(reporte.getEstado()).isNotNull();
        assertThat(reporte.getMovimiento()).isNotNull();
        assertThat(reporte.getValor()).isNotNull();
        assertThat(reporte.getSaldoDisponible()).isNotNull();
    }

    /**
     * 12. GET /reportes con rango sin movimientos → 200 lista vacía
     */
    @Test
    void generarReporte_sinMovimientos_devuelve200ListaVacia() {
        // No se crean movimientos para este cliente en ese rango
        UUID otroCliente = UUID.randomUUID();
        clienteValidationService.registrarCliente(otroCliente, "Sin Movimientos");

        ResponseEntity<List<ReporteDTO>> response = restTemplate.exchange(
                "/reportes?fechaInicio=2020-01-01&fechaFin=2020-12-31&clienteId=" + otroCliente,
                HttpMethod.GET, null,
                new ParameterizedTypeReference<List<ReporteDTO>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
    }

    // ── Errores del cliente: deben responder 4xx, nunca 500 ───────────────────

    /**
     * 13. POST /movimientos con valor 0 o negativo → 400 y el saldo no cambia
     */
    @Test
    void crearMovimiento_valorCeroONegativo_devuelve400() {
        for (String valor : List.of("0", "-50.00")) {
            ResponseEntity<Map> response = restTemplate.postForEntity("/movimientos",
                    buildMovimiento("DEPOSITO", new BigDecimal(valor), numeroCuenta), Map.class);

            assertThat(response.getStatusCode()).as(valor).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat((Map<String, ?>) response.getBody().get("details")).as(valor).containsKey("valor");
        }

        ResponseEntity<CuentaResponseDTO> cuenta = restTemplate.getForEntity("/cuentas/" + numeroCuenta, CuentaResponseDTO.class);
        assertThat(cuenta.getBody().getSaldoDisponible()).isEqualByComparingTo("1000.00");
    }

    /**
     * 14. POST /movimientos con JSON mal formado o numeroCuenta que no es UUID → 400
     */
    @Test
    void crearMovimiento_cuerpoInvalido_devuelve400() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String uuidInvalido = "{\"fecha\":\"2024-06-15\",\"tipoMovimiento\":\"DEPOSITO\",\"valor\":10,\"numeroCuenta\":\"abc\"}";

        for (String cuerpo : List.of("{\"valor\":", uuidInvalido)) {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    "/movimientos", new HttpEntity<>(cuerpo, headers), Map.class);
            assertThat(response.getStatusCode()).as(cuerpo).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * 15. GET /movimientos/{id} con un UUID mal escrito → 400
     */
    @Test
    void buscarMovimiento_uuidInvalido_devuelve400() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/movimientos/abc", Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("error").toString()).contains("id");
    }

    /**
     * 16. GET /reportes sin un parámetro obligatorio o con fecha inválida → 400
     */
    @Test
    void reporte_parametrosInvalidos_devuelve400() {
        ResponseEntity<Map> sinCliente = restTemplate.getForEntity(
                "/reportes?fechaInicio=2024-01-01&fechaFin=2024-12-31", Map.class);
        ResponseEntity<Map> fechaInvalida = restTemplate.getForEntity(
                "/reportes?fechaInicio=2024-13-01&fechaFin=2024-12-31&clienteId=" + clienteId, Map.class);

        assertThat(sinCliente.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(sinCliente.getBody().get("error").toString()).contains("clienteId");
        assertThat(fechaInvalida.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fechaInvalida.getBody().get("error").toString()).contains("fechaInicio");
    }
}
