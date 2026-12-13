-- =============================================================================
-- BaseDatos.sql - Esquema (DDL) y datos de prueba
--
-- Cada microservicio tiene su propia base H2 en memoria, por eso el script
-- tiene dos secciones. Ejecuta cada una en la consola H2 que corresponde:
--   Seccion MS1 -> http://localhost:8081/h2-console  (jdbc:h2:mem:personasdb)
--   Seccion MS2 -> http://localhost:8082/h2-console  (jdbc:h2:mem:cuentasdb)
-- Usuario: sa   Contrasena: (vacia)
--
-- Esquema: es el mismo que Hibernate crea al arrancar a partir de las
-- entidades JPA (ddl-auto: update). Los CREATE TABLE usan IF NOT EXISTS, asi
-- que el script se puede ejecutar completo con la aplicacion corriendo: si las
-- tablas ya existen, solo se insertan los datos.
--
-- Datos: los UUID son fijos para poder usarlos directamente en Postman/Swagger.
-- Las contrasenas de clientes son hashes BCrypt de 1234, 5678 y 1245.
-- Los saldos de cuenta ya reflejan los movimientos cargados.
-- =============================================================================


-- ===== MS1: ms-personas-clientes =============================================

-- ----- Esquema ---------------------------------------------------------------

-- Entidad Cliente (hereda los campos de Persona, que es @MappedSuperclass)
CREATE TABLE IF NOT EXISTS clientes (
    cliente_id      UUID          NOT NULL,   -- PK, generada con @UuidGenerator
    -- Campos heredados de Persona
    identificacion  VARCHAR(255)  NOT NULL,
    nombre          VARCHAR(255)  NOT NULL,
    genero          VARCHAR(255),
    edad            INTEGER,
    direccion       VARCHAR(255),
    telefono        VARCHAR(255),
    -- Campos propios de Cliente
    contrasena      VARCHAR(255)  NOT NULL,   -- hash BCrypt
    estado          BOOLEAN       NOT NULL,
    CONSTRAINT pk_clientes PRIMARY KEY (cliente_id),
    CONSTRAINT uk_clientes_identificacion UNIQUE (identificacion)
);

-- ----- Datos -----------------------------------------------------------------

INSERT INTO clientes (cliente_id, identificacion, nombre, genero, edad, direccion, telefono, contrasena, estado)
VALUES
    ('a1b2c3d4-0001-4000-8000-000000000001', '1234567890', 'Jose Lema',          'Masculino', 30, 'Otavalo sn y principal', '098254785', '$2a$10$htzyQDBPsGYt.C/nx64ZVeVn6leB/5d6h/HOzdBHQZxM9vl4UGsyG', true),
    ('a1b2c3d4-0002-4000-8000-000000000002', '0987654321', 'Marianela Montalvo', 'Femenino',  25, 'Amazonas y NNUU',        '097548965', '$2a$10$kWq3fPmxzJ7sB2R0mHoQLuJXwC.TyCN0PD0ZxDy7e.AQqYt6Km3Me', true),
    ('a1b2c3d4-0003-4000-8000-000000000003', '1122334455', 'Juan Osorio',        'Masculino', 40, '13 junio y Equinoccial', '098765432', '$2a$10$sLBvKDEFSjkbiurQAPBlGOaVZsGSpe07fmFfPAqVbOjpwlohI7Sqm', true);


-- ===== MS2: ms-cuentas-movimientos ===========================================

-- ----- Esquema ---------------------------------------------------------------

-- Entidad Cuenta
-- cliente_id referencia a un cliente de MS1. Esta en otra base de datos, por
-- eso no lleva FOREIGN KEY: la integridad se valida con los eventos de RabbitMQ.
CREATE TABLE IF NOT EXISTS cuentas (
    numero_cuenta     UUID           NOT NULL,   -- PK, generada con @UuidGenerator
    tipo_cuenta       VARCHAR(255)   NOT NULL,
    saldo_inicial     NUMERIC(15,2)  NOT NULL,
    saldo_disponible  NUMERIC(15,2)  NOT NULL,
    estado            BOOLEAN        NOT NULL,
    cliente_id        UUID           NOT NULL,
    CONSTRAINT pk_cuentas PRIMARY KEY (numero_cuenta)
);

-- Entidad Movimiento (valor negativo = RETIRO, positivo = DEPOSITO)
CREATE TABLE IF NOT EXISTS movimientos (
    id               UUID           NOT NULL,   -- PK, generada con @UuidGenerator
    fecha            DATE           NOT NULL,
    tipo_movimiento  VARCHAR(255)   NOT NULL,   -- DEPOSITO | RETIRO
    valor            NUMERIC(15,2)  NOT NULL,
    saldo            NUMERIC(15,2)  NOT NULL,   -- saldo resultante tras el movimiento
    numero_cuenta    UUID           NOT NULL,
    idempotency_key  VARCHAR(100),              -- header Idempotency-Key (opcional)
    CONSTRAINT pk_movimientos PRIMARY KEY (id),
    CONSTRAINT fk_movimientos_cuenta FOREIGN KEY (numero_cuenta) REFERENCES cuentas (numero_cuenta),
    -- Una misma clave no puede generar dos movimientos
    CONSTRAINT uk_movimientos_idempotency_key UNIQUE (idempotency_key)
);

-- ----- Datos -----------------------------------------------------------------

-- El UUID de cada cuenta termina con su numero de cuenta de referencia
INSERT INTO cuentas (numero_cuenta, tipo_cuenta, saldo_inicial, saldo_disponible, estado, cliente_id)
VALUES
    ('c0000000-0000-4000-8000-000000478758', 'Ahorro',    2000.00, 1425.00, true, 'a1b2c3d4-0001-4000-8000-000000000001'),
    ('c0000000-0000-4000-8000-000000225487', 'Corriente',  100.00,  700.00, true, 'a1b2c3d4-0002-4000-8000-000000000002'),
    ('c0000000-0000-4000-8000-000000495878', 'Ahorro',       0.00,  150.00, true, 'a1b2c3d4-0003-4000-8000-000000000003'),
    ('c0000000-0000-4000-8000-000000496825', 'Ahorro',     540.00,    0.00, true, 'a1b2c3d4-0002-4000-8000-000000000002');

INSERT INTO movimientos (id, fecha, tipo_movimiento, valor, saldo, numero_cuenta)
VALUES
    ('d0000000-0000-4000-8000-000000000001', '2022-02-10', 'RETIRO',   -575.00, 1425.00, 'c0000000-0000-4000-8000-000000478758'),
    ('d0000000-0000-4000-8000-000000000002', '2022-02-10', 'DEPOSITO',  600.00,  700.00, 'c0000000-0000-4000-8000-000000225487'),
    ('d0000000-0000-4000-8000-000000000003', '2022-02-10', 'DEPOSITO',  150.00,  150.00, 'c0000000-0000-4000-8000-000000495878'),
    ('d0000000-0000-4000-8000-000000000004', '2022-02-08', 'RETIRO',   -540.00,    0.00, 'c0000000-0000-4000-8000-000000496825');
