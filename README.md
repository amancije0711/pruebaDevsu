# Sistema de Microservicios – Devsu

Arquitectura de dos microservicios Spring Boot que se comunican de forma asíncrona mediante RabbitMQ.

```
ms-personas-clientes  (puerto 8081)  →  RabbitMQ  →  ms-cuentas-movimientos  (puerto 8082)
```

---

## Estructura del proyecto

```
PruebaDevsu/
├── docker-compose.yml
├── BaseDatos.sql
├── ms-personas-clientes/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/devsu/personas/
│       │   ├── config/          RabbitMQConfig
│       │   ├── controller/      ClienteController
│       │   ├── dto/             ClienteRequestDTO, ClienteResponseDTO
│       │   ├── entity/          Persona (MappedSuperclass), Cliente
│       │   ├── exception/       GlobalExceptionHandler, ResourceNotFoundException, BusinessException
│       │   ├── messaging/       ClienteEventPublisher
│       │   └── service/         ClienteService + impl/ClienteServiceImpl
│       └── test/java/com/devsu/personas/
│           └── service/         ClienteServiceTest
└── ms-cuentas-movimientos/
    ├── Dockerfile
    ├── pom.xml
    └── src/
        ├── main/java/com/devsu/cuentas/
        │   ├── config/          RabbitMQConfig
        │   ├── controller/      CuentaController, MovimientoController
        │   ├── dto/             CuentaRequestDTO, CuentaResponseDTO,
        │   │                    MovimientoRequestDTO, MovimientoResponseDTO, ReporteDTO
        │   ├── entity/          Cuenta, Movimiento
        │   ├── exception/       GlobalExceptionHandler, SaldoInsuficienteException,
        │   │                    ResourceNotFoundException, BusinessException
        │   ├── messaging/       ClienteEventConsumer
        │   └── service/         CuentaService, MovimientoService, ClienteValidationService
        │                        + impl/CuentaServiceImpl, impl/MovimientoServiceImpl
        └── test/java/com/devsu/cuentas/
            └── service/         CuentaServiceTest, MovimientoServiceTest
```

---

## Requisitos previos

| Herramienta | Versión mínima |
|---|---|
| Java | 17 |
| Maven | 3.9+ |
| Docker | 24+ |
| Docker Compose | 2.x |

---

## Opción A – Ejecución con Docker Compose (recomendada)

```bash
# 1. Ir a la raíz del proyecto
cd PruebaDevsu

# 2. Construir imágenes y levantar todos los servicios
docker compose up --build

# 3. Verificar que los tres contenedores estén corriendo
docker compose ps
```

| Servicio | URL |
|---|---|
| ms-personas-clientes | http://localhost:8081 |
| ms-cuentas-movimientos | http://localhost:8082 |
| RabbitMQ Management | http://localhost:15672 (guest / guest) |
| H2 Console MS1 | http://localhost:8081/h2-console |
| H2 Console MS2 | http://localhost:8082/h2-console |

Para detener:
```bash
docker compose down
```

---

## Opción B – Ejecución local (sin Docker)

Requiere RabbitMQ corriendo en `localhost:5672`. Con Docker solo para Rabbit:

```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3.13-management-alpine
```

Luego, en dos terminales distintas:

```bash
# Terminal 1 – MS1
cd ms-personas-clientes
mvn spring-boot:run

# Terminal 2 – MS2
cd ms-cuentas-movimientos
mvn spring-boot:run
```

---

## Ejecutar pruebas unitarias

```bash
# MS1
cd ms-personas-clientes
mvn test

# MS2
cd ms-cuentas-movimientos
mvn test
```

---

## API Reference

### ms-personas-clientes  `http://localhost:8081`

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/clientes` | Crear cliente |
| GET | `/clientes` | Listar todos |
| GET | `/clientes/{clienteId}` | Buscar por clienteId |
| PUT | `/clientes/{clienteId}` | Actualizar completo |
| PATCH | `/clientes/{clienteId}` | Actualizar parcial |
| DELETE | `/clientes/{clienteId}` | Eliminar |

**POST /clientes – body de ejemplo:**
```json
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

---

### ms-cuentas-movimientos  `http://localhost:8082`

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/cuentas` | Crear cuenta |
| GET | `/cuentas` | Listar todas |
| GET | `/cuentas/{numeroCuenta}` | Buscar cuenta |
| PUT | `/cuentas/{numeroCuenta}` | Actualizar completo |
| PATCH | `/cuentas/{numeroCuenta}` | Actualizar parcial |
| DELETE | `/cuentas/{numeroCuenta}` | Eliminar cuenta |
| POST | `/movimientos` | Crear movimiento |
| GET | `/movimientos` | Listar todos |
| GET | `/movimientos/{id}` | Buscar movimiento |
| GET | `/cuentas/{numeroCuenta}/movimientos` | Movimientos por cuenta |
| GET | `/reportes` | Reporte de estado de cuenta |

**POST /cuentas – body de ejemplo:**

> ⚠️ El `clienteId` debe haber sido registrado primero en MS1 para que el evento llegue a MS2 vía RabbitMQ.

```json
{
  "numeroCuenta": "478758",
  "tipoCuenta": "Ahorro",
  "saldoInicial": 500.00,
  "estado": true,
  "clienteId": "CLI-001"
}
```

**POST /movimientos – body de ejemplo:**
```json
{
  "fecha": "2024-01-10",
  "tipoMovimiento": "RETIRO",
  "valor": 575.00,
  "numeroCuenta": "225487"
}
```

**GET /reportes – parámetros:**
```
GET /reportes?fechaInicio=2024-01-01&fechaFin=2024-01-31&clienteId=CLI-001
```

Respuesta de ejemplo:
```json
[
  {
    "fecha": "2024-01-10",
    "cliente": "Jose Lema",
    "numeroCuenta": "478758",
    "tipoCuenta": "Ahorro",
    "saldoInicial": 500.00,
    "estado": true,
    "movimiento": "DEPOSITO",
    "valor": 500.00,
    "saldoDisponible": 1000.00
  }
]
```

**Error de saldo insuficiente (HTTP 400):**
```json
{ "error": "Saldo no disponible" }
```

---

## Flujo de comunicación asíncrona

```
1. POST /clientes (MS1)
   └─► ClienteServiceImpl.crear()
       └─► ClienteEventPublisher.publicarClienteCreado()
           └─► RabbitMQ exchange: "cliente-creado"
               └─► MS2: ClienteEventConsumer.clienteCreado()
                   └─► ClienteValidationService.registrarCliente()

2. POST /cuentas (MS2)
   └─► CuentaServiceImpl.crear()
       └─► ClienteValidationService.clienteExiste()  ← valida integridad referencial
```

---

## Cargar datos de prueba (H2)

Acceder a la consola H2 y ejecutar el script:

- MS1: http://localhost:8081/h2-console  →  JDBC URL: `jdbc:h2:mem:personasdb`
- MS2: http://localhost:8082/h2-console  →  JDBC URL: `jdbc:h2:mem:cuentasdb`

Copiar y pegar el contenido de `BaseDatos.sql` en la consola correspondiente.

> **Nota:** Los datos de clientes van en la consola de MS1 y los de cuentas/movimientos en la de MS2.

---

## Notas de diseño

- **Base de datos:** H2 en memoria con `DB_CLOSE_DELAY=-1` para mantener los datos mientras la JVM esté activa. Cambiar a PostgreSQL requiere solo modificar el `application.yml` y agregar el driver.
- **Contraseñas:** Se almacenan con BCrypt en la entidad. El campo `contrasena` del `ClienteResponseDTO` está omitido intencionalmente.
- **clienteId:** Generado automáticamente (UUID corto) al crear el cliente. Es el identificador de negocio que viaja por el bus de mensajes.
- **Integridad referencial:** Implementada mediante proyección en memoria (`ClienteValidationService`). En producción se reemplazaría por una tabla de proyección persistida.
- **Tolerancia a fallos de RabbitMQ:** `ClienteEventPublisher` loguea una advertencia si RabbitMQ no está disponible pero no falla la operación de creación de cliente. En producción se agregaría un mecanismo de reintentos (Spring Retry).
