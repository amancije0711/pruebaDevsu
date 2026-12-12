-- =============================================================================
-- BaseDatos.sql  –  Datos de prueba para el sistema de Personas/Clientes/Cuentas
-- Compatible con H2 (modo memoria) y PostgreSQL
-- =============================================================================

-- -----------------------------------------------------------------------------
-- CLIENTES (ms-personas-clientes · tabla: clientes)
-- Contraseñas en texto plano para referencia; en la app se almacenan con BCrypt
-- -----------------------------------------------------------------------------
INSERT INTO clientes (identificacion, nombre, genero, edad, direccion, telefono, cliente_id, contrasena, estado)
VALUES
    ('1234567890', 'Jose Lema',           'Masculino', 30, 'Otavalo sn y principal', '098254785', 'CLI-001', '1234',    true),
    ('0987654321', 'Marianela Montalvo',  'Femenino',  25, 'Amazonas y NNUU',        '097548965', 'CLI-002', '5678',    true),
    ('1122334455', 'Juan Osorio',         'Masculino', 40, '13 junio y Equinoccial', '098765432', 'CLI-003', '1245',    true);

-- -----------------------------------------------------------------------------
-- CUENTAS (ms-cuentas-movimientos · tabla: cuentas)
-- -----------------------------------------------------------------------------
INSERT INTO cuentas (numero_cuenta, tipo_cuenta, saldo_inicial, saldo_disponible, estado, cliente_id)
VALUES
    ('478758',  'Ahorro',   500.00,  500.00,  true,  'CLI-001'),
    ('225487',  'Corriente', 100.00, 100.00,  true,  'CLI-002'),
    ('495878',  'Ahorro',     0.00,   0.00,   true,  'CLI-003'),
    ('496825',  'Ahorro',   540.00,  540.00,  true,  'CLI-002');

-- -----------------------------------------------------------------------------
-- MOVIMIENTOS (ms-cuentas-movimientos · tabla: movimientos)
-- valor negativo = Retiro   /   valor positivo = Depósito
-- -----------------------------------------------------------------------------
INSERT INTO movimientos (fecha, tipo_movimiento, valor, saldo, numero_cuenta)
VALUES
    ('2024-01-10', 'DEPOSITO',   500.00,  1000.00, '478758'),
    ('2024-01-10', 'RETIRO',    -575.00,   425.00, '225487'),
    ('2024-01-10', 'DEPOSITO',   150.00,   150.00, '495878'),
    ('2024-02-08', 'RETIRO',    -540.00,     0.00, '496825');
