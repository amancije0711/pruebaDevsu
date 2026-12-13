package com.devsu.cuentas.integration;

import com.devsu.cuentas.dto.CuentaRequestDTO;
import com.devsu.cuentas.dto.CuentaResponseDTO;
import com.devsu.cuentas.dto.MovimientoRequestDTO;
import com.devsu.cuentas.dto.MovimientoResponseDTO;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de concurrencia (bloqueo pesimista) e idempotencia (Idempotency-Key)
 * sobre POST /movimientos, con el contexto real de Spring y H2.
 */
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
class MovimientoConcurrenciaIdempotenciaIntegrationTest {

    private static final String KEY = "Idempotency-Key";
    private static final LocalDate FECHA = LocalDate.of(2024, 6, 15);

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private ClienteValidationService clienteValidationService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockBean private ClienteEventConsumer clienteEventConsumer;

    private UUID numeroCuenta;

    @BeforeEach
    void setUp() {
        // La base de pruebas la crea Spring, sin la URL de application.yml.
        // Se fija aquí el mismo tiempo de espera de bloqueo que en producción.
        jdbcTemplate.execute("SET DEFAULT_LOCK_TIMEOUT 10000");

        UUID clienteId = UUID.randomUUID();
        clienteValidationService.registrarCliente(clienteId, "Cliente Concurrencia");

        CuentaRequestDTO cuenta = new CuentaRequestDTO("AHORRO", new BigDecimal("1000.00"), true, clienteId);
        numeroCuenta = restTemplate.postForEntity("/cuentas", cuenta, CuentaResponseDTO.class)
                .getBody().getNumeroCuenta();
    }

    // ── CONCURRENCIA ──────────────────────────────────────────────────────────

    /**
     * 20 retiros de 100 simultáneos sobre una cuenta con 1000.
     * Sin bloqueo, varios leerían el mismo saldo y se retiraría más de lo que hay.
     * Con bloqueo, exactamente 10 se aprueban y 10 reciben "Saldo no disponible".
     */
    @Test
    void retirosSimultaneos_noRetiranMasDelSaldo() throws Exception {
        List<ResponseEntity<Map>> respuestas = enParalelo(20,
                () -> post(movimiento("RETIRO", "100.00"), null, Map.class));

        long aprobados = respuestas.stream().filter(r -> r.getStatusCode() == HttpStatus.CREATED).count();
        long rechazados = respuestas.stream()
                .filter(r -> r.getStatusCode() == HttpStatus.BAD_REQUEST
                        && "Saldo no disponible".equals(r.getBody().get("error")))
                .count();

        assertThat(aprobados).isEqualTo(10);
        assertThat(rechazados).isEqualTo(10);
        assertThat(saldoDisponible()).isEqualByComparingTo("0.00");
        assertThat(movimientosDeLaCuenta()).hasSize(10);
    }

    /**
     * 30 depósitos de 10 simultáneos: ninguno puede perderse.
     * El saldo final debe ser 1000 + 30 x 10 = 1300.
     */
    @Test
    void depositosSimultaneos_noPierdenActualizaciones() throws Exception {
        List<ResponseEntity<MovimientoResponseDTO>> respuestas = enParalelo(30,
                () -> post(movimiento("DEPOSITO", "10.00"), null, MovimientoResponseDTO.class));

        assertThat(respuestas).allMatch(r -> r.getStatusCode() == HttpStatus.CREATED);
        assertThat(saldoDisponible()).isEqualByComparingTo("1300.00");

        // Cada movimiento registra un saldo resultante distinto: 1010, 1020, ..., 1300
        List<BigDecimal> saldos = movimientosDeLaCuenta().stream()
                .map(MovimientoResponseDTO::getSaldo).sorted().toList();
        for (int i = 0; i < saldos.size(); i++) {
            assertThat(saldos.get(i)).isEqualByComparingTo(BigDecimal.valueOf(1010 + 10L * i));
        }
    }

    // ── IDEMPOTENCIA ──────────────────────────────────────────────────────────

    /** Reintento con la misma clave: devuelve el mismo movimiento y no lo aplica dos veces. */
    @Test
    void mismaClave_secuencial_aplicaUnaSolaVez() {
        String clave = UUID.randomUUID().toString();

        ResponseEntity<MovimientoResponseDTO> primera = post(movimiento("RETIRO", "100.00"), clave, MovimientoResponseDTO.class);
        ResponseEntity<MovimientoResponseDTO> segunda = post(movimiento("RETIRO", "100.00"), clave, MovimientoResponseDTO.class);

        assertThat(primera.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(primera.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("false");
        assertThat(segunda.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(segunda.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(segunda.getBody().getId()).isEqualTo(primera.getBody().getId());
        assertThat(segunda.getBody().getSaldo()).isEqualByComparingTo("900.00");

        assertThat(saldoDisponible()).isEqualByComparingTo("900.00");
        assertThat(movimientosDeLaCuenta()).hasSize(1);
    }

    /** 10 reintentos simultáneos con la misma clave: se registra un solo movimiento. */
    @Test
    void mismaClave_simultanea_aplicaUnaSolaVez() throws Exception {
        String clave = UUID.randomUUID().toString();

        List<ResponseEntity<MovimientoResponseDTO>> respuestas = enParalelo(10,
                () -> post(movimiento("DEPOSITO", "50.00"), clave, MovimientoResponseDTO.class));

        assertThat(respuestas).allMatch(r -> r.getStatusCode() == HttpStatus.CREATED);
        assertThat(respuestas.stream().map(r -> r.getBody().getId()).distinct()).hasSize(1);
        assertThat(respuestas.stream()
                .filter(r -> "false".equals(r.getHeaders().getFirst("Idempotent-Replayed")))).hasSize(1);

        assertThat(saldoDisponible()).isEqualByComparingTo("1050.00");
        assertThat(movimientosDeLaCuenta()).hasSize(1);
    }

    /** La misma clave con otro valor es un error del cliente: 409 y nada cambia. */
    @Test
    void mismaClave_conOtrosDatos_devuelve409() {
        String clave = UUID.randomUUID().toString();
        post(movimiento("RETIRO", "100.00"), clave, MovimientoResponseDTO.class);

        ResponseEntity<Map> conflicto = post(movimiento("RETIRO", "300.00"), clave, Map.class);

        assertThat(conflicto.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflicto.getBody().get("error").toString()).contains(clave);
        assertThat(saldoDisponible()).isEqualByComparingTo("900.00");
        assertThat(movimientosDeLaCuenta()).hasSize(1);
    }

    /** Claves distintas son operaciones distintas: se aplican las dos. */
    @Test
    void clavesDistintas_aplicanAmbas() {
        post(movimiento("DEPOSITO", "50.00"), UUID.randomUUID().toString(), MovimientoResponseDTO.class);
        post(movimiento("DEPOSITO", "50.00"), UUID.randomUUID().toString(), MovimientoResponseDTO.class);

        assertThat(saldoDisponible()).isEqualByComparingTo("1100.00");
        assertThat(movimientosDeLaCuenta()).hasSize(2);
    }

    /** Un intento rechazado no consume la clave: al corregir el saldo, el reintento se aplica. */
    @Test
    void claveDeIntentoRechazado_sePuedeReintentar() {
        String clave = UUID.randomUUID().toString();

        ResponseEntity<Map> rechazado = post(movimiento("RETIRO", "1500.00"), clave, Map.class);
        assertThat(rechazado.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        post(movimiento("DEPOSITO", "600.00"), UUID.randomUUID().toString(), MovimientoResponseDTO.class);
        ResponseEntity<MovimientoResponseDTO> reintento = post(movimiento("RETIRO", "1500.00"), clave, MovimientoResponseDTO.class);

        assertThat(reintento.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(reintento.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("false");
        assertThat(saldoDisponible()).isEqualByComparingTo("100.00");
    }

    /** Clave vacía o de más de 100 caracteres: 400. */
    @Test
    void claveInvalida_devuelve400() {
        assertThat(post(movimiento("DEPOSITO", "10.00"), " ", Map.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(post(movimiento("DEPOSITO", "10.00"), "x".repeat(101), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(saldoDisponible()).isEqualByComparingTo("1000.00");
    }

    /** Sin el header todo funciona como antes: cada POST es un movimiento nuevo. */
    @Test
    void sinClave_cadaPostEsUnMovimientoNuevo() {
        ResponseEntity<MovimientoResponseDTO> r1 = post(movimiento("DEPOSITO", "10.00"), null, MovimientoResponseDTO.class);
        ResponseEntity<MovimientoResponseDTO> r2 = post(movimiento("DEPOSITO", "10.00"), null, MovimientoResponseDTO.class);

        assertThat(r1.getBody().getId()).isNotEqualTo(r2.getBody().getId());
        assertThat(saldoDisponible()).isEqualByComparingTo("1020.00");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private MovimientoRequestDTO movimiento(String tipo, String valor) {
        return new MovimientoRequestDTO(FECHA, tipo, new BigDecimal(valor), numeroCuenta);
    }

    private <T> ResponseEntity<T> post(MovimientoRequestDTO body, String idempotencyKey, Class<T> tipo) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (idempotencyKey != null) {
            headers.set(KEY, idempotencyKey);
        }
        return restTemplate.postForEntity("/movimientos", new HttpEntity<>(body, headers), tipo);
    }

    /** Lanza n tareas que arrancan a la vez y espera todas las respuestas. */
    private <T> List<T> enParalelo(int n, Supplier<T> tarea) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch salida = new CountDownLatch(1);
        try {
            List<Future<T>> futuros = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                futuros.add(pool.submit(() -> {
                    salida.await();
                    return tarea.get();
                }));
            }
            salida.countDown();
            List<T> resultados = new ArrayList<>();
            for (Future<T> f : futuros) {
                resultados.add(f.get(60, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            pool.shutdownNow();
        }
    }

    private BigDecimal saldoDisponible() {
        return restTemplate.getForEntity("/cuentas/" + numeroCuenta, CuentaResponseDTO.class)
                .getBody().getSaldoDisponible();
    }

    private List<MovimientoResponseDTO> movimientosDeLaCuenta() {
        return restTemplate.exchange("/cuentas/" + numeroCuenta + "/movimientos", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<MovimientoResponseDTO>>() {}).getBody();
    }
}
