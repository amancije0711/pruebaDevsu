# Sistema de Microservicios - Devsu

Dos microservicios Spring Boot 3 (Java 17) que se comunican de forma asíncrona con RabbitMQ (Spring Cloud Stream). Cada uno tiene su propia base de datos H2 en memoria.

```
ms-personas-clientes (8081) --RabbitMQ--> ms-cuentas-movimientos (8082)
```

| Servicio | Responsabilidad |
|---|---|
| `ms-personas-clientes` | CRUD de clientes. Publica un evento al crear un cliente y otro al cambiar su estado. |
| `ms-cuentas-movimientos` | CRUD de cuentas, movimientos y reporte. Consume los eventos de clientes. |

---

## Estructura

```
PruebaDevsu/
├── docker-compose.yml          RabbitMQ + ambos microservicios
├── BaseDatos.sql               datos de prueba (dos secciones: MS1 y MS2)
├── postman_collection.json     34 requests con aserciones
├── ms-personas-clientes/       Dockerfile, pom.xml, src/
│   └── com.devsu.personas      config, controller, dto, entity, exception, messaging, repository, service
└── ms-cuentas-movimientos/     Dockerfile, pom.xml, src/
    └── com.devsu.cuentas       config, controller, dto, entity, exception, messaging, repository, service
```

---

## Requisitos

- Docker y Docker Compose (para la opción recomendada).
- Para ejecución local: Java 17 y Maven 3.9+, más un RabbitMQ en `localhost:5672`.

---

## Ejecución con Docker Compose (recomendada)

```bash
docker compose up --build
```

| Servicio | URL |
|---|---|
| ms-personas-clientes | http://localhost:8081 |
| ms-cuentas-movimientos | http://localhost:8082 |
| Swagger MS1 | http://localhost:8081/swagger-ui/index.html |
| Swagger MS2 | http://localhost:8082/swagger-ui/index.html |
| RabbitMQ (guest/guest) | http://localhost:15672 |
| Consola H2 MS1 | http://localhost:8081/h2-console (`jdbc:h2:mem:personasdb`, usuario `sa`, sin contraseña) |
| Consola H2 MS2 | http://localhost:8082/h2-console (`jdbc:h2:mem:cuentasdb`, usuario `sa`, sin contraseña) |

Para detener: `docker compose down`. Al ser H2 en memoria, los datos se pierden cuando se detiene el contenedor.

### Ejecución local sin Docker

```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3.13-management-alpine

cd ms-personas-clientes   && mvn spring-boot:run     # terminal 1
cd ms-cuentas-movimientos && mvn spring-boot:run     # terminal 2
```

---

## Pruebas

Hay pruebas unitarias (JUnit + Mockito) y de integración (`@SpringBootTest` con H2, sin RabbitMQ real).

```bash
cd ms-personas-clientes   && mvn test     # 21 pruebas
cd ms-cuentas-movimientos && mvn test     # 57 pruebas (incluye concurrencia e idempotencia)
```

Si no tienes Maven instalado, se pueden ejecutar con Docker:

```bash
cd ms-personas-clientes
docker run --rm -v "$PWD":/app -v "$HOME/.m2":/root/.m2 -w /app maven:3.9.6-eclipse-temurin-17 mvn -B test
```

La colección Postman completa se puede correr con Newman (con el stack levantado):

```bash
docker run --rm -v "$PWD":/etc/newman postman/newman run postman_collection.json \
  --env-var ms1_url=http://host.docker.internal:8081 \
  --env-var ms2_url=http://host.docker.internal:8082
```

---

## API

Todos los identificadores (`clienteId`, `numeroCuenta`, `id` de movimiento) son UUID generados por el sistema con `@UuidGenerator` de Hibernate. El cliente nunca los envía al crear.

### ms-personas-clientes (`:8081`)

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/clientes` | Crear cliente |
| GET | `/clientes` | Listar |
| GET | `/clientes/{clienteId}` | Buscar |
| PUT | `/clientes/{clienteId}` | Actualizar completo |
| PATCH | `/clientes/{clienteId}` | Actualizar parcial (por ejemplo, solo `estado`) |
| DELETE | `/clientes/{clienteId}` | Eliminar |

```json
POST /clientes
{
  "identificacion": "1234567890",
  "nombre": "Jose Lema",
  "genero": "Masculino",
  "edad": 30,
  "direccion": "Otavalo sn y principal",
  "telefono": "098254785",
  "contrasena": "1234",
  "estado": true
}
```

La respuesta incluye el `clienteId` generado. La contraseña se guarda con BCrypt y nunca se devuelve.

### ms-cuentas-movimientos (`:8082`)

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/cuentas` | Crear cuenta |
| GET | `/cuentas`, `/cuentas/{numeroCuenta}` | Listar / buscar |
| PUT, PATCH | `/cuentas/{numeroCuenta}` | Actualizar |
| DELETE | `/cuentas/{numeroCuenta}` | Eliminar |
| POST | `/movimientos` | Crear movimiento |
| GET | `/movimientos`, `/movimientos/{id}` | Listar / buscar |
| GET | `/cuentas/{numeroCuenta}/movimientos` | Movimientos de una cuenta |
| GET | `/reportes?fechaInicio=&fechaFin=&clienteId=` | Reporte de estado de cuenta |

```json
POST /cuentas        (el numeroCuenta lo genera el sistema)
{ "tipoCuenta": "Ahorro", "saldoInicial": 500.00, "estado": true, "clienteId": "<uuid del cliente>" }

POST /movimientos    (valor siempre positivo; el tipo define el signo guardado)
{ "fecha": "2024-01-10", "tipoMovimiento": "RETIRO", "valor": 100.00, "numeroCuenta": "<uuid de la cuenta>" }
```

### Reglas de negocio

- **Signo del movimiento:** el `valor` se envía siempre mayor que cero (0 o negativo responde 400). Un `DEPOSITO` se guarda con valor positivo y un `RETIRO` con valor negativo.
- **Saldo insuficiente (F3):** si un retiro deja el saldo en negativo, responde HTTP 400 con `{"error": "Saldo no disponible"}` y no guarda nada.
- **Saldo inicial:** no puede ser negativo (HTTP 400).
- **Integridad referencial:** no se crea una cuenta para un `clienteId` que MS2 no conoce, ni se reasigna una cuenta existente a uno (HTTP 400).
- **Cliente inhabilitado:** antes de cada movimiento se verifica el estado del cliente. Si está inactivo, se rechaza cualquier depósito o retiro (HTTP 400). El estado y el saldo de la cuenta no cambian, y al reactivar al cliente puede volver a operar.
- **Cuenta inactiva:** no admite movimientos (HTTP 400).
- **Movimientos simultáneos:** se procesan de a uno por cuenta, así que nunca se retira más del saldo disponible. Ver [Concurrencia e idempotencia](#concurrencia-e-idempotencia).
- **Reintentos:** con el header `Idempotency-Key`, un reintento de `POST /movimientos` no duplica el movimiento.

### Respuestas de error

Todos los errores devuelven un JSON con `timestamp`, `status` y `error`. Los de validación agregan `details` con el mensaje de cada campo. La excepción es el saldo insuficiente, que responde solo `{"error": "Saldo no disponible"}`.

| Situación | HTTP |
|---|---|
| Datos inválidos (en `POST`, `PUT` o `PATCH`), JSON mal formado, parámetro faltante o con formato inválido (UUID, fecha) | 400 |
| Regla de negocio (saldo insuficiente, cuenta inactiva, cliente inhabilitado o no registrado) | 400 |
| Cliente, cuenta, movimiento o ruta inexistente | 404 |
| Método HTTP no permitido | 405 |
| `Idempotency-Key` reutilizada con otros datos, o cuenta bloqueada por otra operación | 409 |
| `Content-Type` distinto de `application/json` | 415 |
| Error no previsto (el detalle queda en el log) | 500 |

Ejemplo de reporte:

```json
[
  {
    "fecha": "2022-02-10",
    "cliente": "Jose Lema",
    "numeroCuenta": "c0000000-0000-4000-8000-000000478758",
    "tipoCuenta": "Ahorro",
    "saldoInicial": 2000.00,
    "estado": true,
    "movimiento": "RETIRO",
    "valor": -575.00,
    "saldoDisponible": 1425.00
  }
]
```

---

## Concurrencia e idempotencia

`POST /movimientos` resuelve dos problemas distintos que pueden aparecer en operaciones de dinero.

### Concurrencia: bloqueo pesimista

**Problema.** Registrar un movimiento implica leer el saldo, calcular el nuevo y guardarlo. Si dos retiros de 80 llegan al mismo tiempo sobre una cuenta con 100, los dos pueden leer 100 antes de que el otro guarde. Ambos se aprueban, se retiran 160 y el saldo queda en 20. Es una condición de carrera: la regla "Saldo no disponible" no se aplica.

**Solución.** La cuenta se lee con bloqueo pesimista (`SELECT ... FOR UPDATE`) en `CuentaRepository.findByIdForUpdate`, con `@Lock(LockModeType.PESSIMISTIC_WRITE)`. Mientras un movimiento está en curso, cualquier otro sobre la misma cuenta espera a que termine y lee el saldo ya actualizado. Los movimientos sobre cuentas distintas no se bloquean entre sí.

- El tiempo máximo de espera del bloqueo es 10 segundos (`DEFAULT_LOCK_TIMEOUT=10000` en la URL de H2).
- Si se supera, responde HTTP 409 con `"La cuenta está siendo usada por otra operación. Intente de nuevo."`.

### Idempotencia: header `Idempotency-Key`

**Problema.** Si el cliente envía un retiro y la respuesta se pierde (por ejemplo, un corte de red), no sabe si se procesó. Si reintenta, el retiro se aplica dos veces. Esto pasa aunque los requests lleguen uno después del otro.

**Solución.** El cliente envía en el header `Idempotency-Key` un valor único por operación, por ejemplo un UUID, y usa el mismo valor en los reintentos. La clave se guarda en la columna `movimientos.idempotency_key`, que es única.

| Situación | Respuesta |
|---|---|
| Clave nueva | 201, se registra el movimiento. Header `Idempotent-Replayed: false` |
| Clave ya usada, mismos datos | 201 con el movimiento original, sin volver a aplicarlo. Header `Idempotent-Replayed: true` |
| Clave ya usada, otros datos (cuenta, tipo, valor o fecha) | 409, no se registra nada |
| Clave vacía o de más de 100 caracteres | 400 |
| Sin header | Como antes: cada request es un movimiento nuevo |

```bash
curl -X POST http://localhost:8082/movimientos \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: 6f1c2a9e-3b7d-4e21-9a55-0c8f1e2d4b73" \
  -d '{"fecha":"2024-01-10","tipoMovimiento":"RETIRO","valor":50,"numeroCuenta":"<uuid de la cuenta>"}'
```

Detalles del comportamiento:

- La clave se revisa con la cuenta ya bloqueada. Así, si llegan varios reintentos con la misma clave al mismo tiempo, se registra un solo movimiento y los demás reciben el original.
- La clave se revisa antes que las otras validaciones. Un reintento devuelve el movimiento original aunque después el cliente se haya inhabilitado.
- Solo se guarda la clave de los movimientos registrados. Si el intento fue rechazado (por ejemplo, por saldo insuficiente), la clave no queda usada y el reintento se evalúa de nuevo.
- La restricción única de la columna es un respaldo: si dos requests con la misma clave sobre cuentas distintas llegaran a insertar a la vez, la base rechaza el segundo (HTTP 409).

### Cómo se probó

`MovimientoConcurrenciaIdempotenciaIntegrationTest` lanza requests reales en paralelo contra la aplicación:

- 20 retiros simultáneos de 100 sobre 1000: se aprueban 10, se rechazan 10 y el saldo queda en 0.
- 30 depósitos simultáneos de 10: el saldo final es exactamente 1300.
- 10 reintentos simultáneos con la misma clave: un solo movimiento.
- Reintento secuencial, clave con otros datos, clave de un intento rechazado, clave inválida y requests sin clave.

Para confirmar que las pruebas detectan el problema, se ejecutaron sin el bloqueo. Fallaron tres: se aprobaron los 20 retiros sobre 1000, se perdieron 170 de los depósitos y la misma clave generó movimientos duplicados.

---

## Comunicación asíncrona

```
POST /clientes (MS1)
  -> evento "clienteCreado" {clienteId, nombre, estado}  -> exchange "cliente-creado"
       -> MS2 registra el cliente en memoria (ClienteValidationService)

PATCH/PUT /clientes (MS1) con cambio de estado
  -> evento {clienteId, estado}  -> mismo exchange
       -> MS2 actualiza el estado del cliente en memoria

POST /cuentas y POST /movimientos (MS2)
  -> consultan ese registro (sin llamar a MS1 por HTTP)
```

La cola `cliente-creado.cuentas-service` la declaran los dos servicios (MS1 con `required-groups`). Si MS1 publica un evento antes de que MS2 arranque, el mensaje espera en la cola y MS2 lo procesa al iniciar.

El registro vive en memoria de MS2. Si MS2 se reinicia, solo conoce a los clientes creados después del reinicio, así que hay que volver a crearlos en MS1 para poder abrirles cuentas.

---

## Datos de prueba

`BaseDatos.sql` contiene el esquema (`CREATE TABLE` de `clientes`, `cuentas` y `movimientos`, con sus llaves y restricciones) y los datos de prueba. El esquema es el mismo que Hibernate crea al arrancar desde las entidades JPA. Los `CREATE TABLE` usan `IF NOT EXISTS`, así que el script se puede ejecutar con la aplicación corriendo.

Tiene dos secciones porque cada microservicio tiene su propia base:

1. Abre `http://localhost:8081/h2-console` y ejecuta la sección **MS1** (clientes).
2. Abre `http://localhost:8082/h2-console` y ejecuta la sección **MS2** (cuentas y movimientos).

Los clientes cargados por SQL no generan eventos de RabbitMQ, así que MS2 no los conoce. Sus cuentas y movimientos cargados por SQL funcionan (consultas, depósitos, retiros y reportes), pero para crear una cuenta nueva el cliente debe crearse con `POST /clientes`. En los reportes de estos clientes aparece el `clienteId` en lugar del nombre.

Los UUID son fijos. Por ejemplo, la cuenta 478758 de Jose Lema es `c0000000-0000-4000-8000-000000478758` y su `clienteId` es `a1b2c3d4-0001-4000-8000-000000000001`.

---

## Notas de diseño

- **Base de datos:** H2 en memoria con `DB_CLOSE_DELAY=-1`, para que los datos duren mientras corre la aplicación. Pasar a PostgreSQL solo requiere cambiar el `application.yml` y agregar el driver.
- **Imagen Docker:** los Dockerfile son multietapa (Maven para compilar, `eclipse-temurin:17-jre` para ejecutar).
- **Llaves primarias:** `clienteId`, `numeroCuenta` y `id` de movimiento son UUID. La `identificacion` del cliente es única, pero no es la llave primaria.
