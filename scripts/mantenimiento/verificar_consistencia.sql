-- ==============================================================================
-- Verificacion de consistencia tras restaurar una copia de PostgreSQL
-- Hotel Wyndham Costa del Sol Chiclayo
--
-- Se ejecuta sobre la base restaurada (solo lectura). Muestra el resultado de
-- cada comprobacion y termina con error si alguna falla.
-- ==============================================================================
\set ON_ERROR_STOP on
\pset footer off

CREATE TEMP TABLE verificacion (
    orden      INT,
    control    TEXT,
    valor      BIGINT,
    esperado   TEXT,
    resultado  TEXT
);

-- 1. Estructura: las 17 tablas del esquema
INSERT INTO verificacion
SELECT 1, 'Tablas del esquema presentes', COUNT(*), '17',
       CASE WHEN COUNT(*) = 17 THEN 'OK' ELSE 'FALLO' END
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name IN ('roles', 'usuarios', 'tipos_habitacion', 'habitaciones', 'bloqueos_habitacion',
                     'paquetes', 'paquete_detalles', 'platos_restaurante', 'servicios_adicionales',
                     'reservas', 'reserva_servicios_detalle', 'consultas_contacto', 'estancias',
                     'huespedes_estancia', 'pagos', 'comprobantes', 'auditoria');

-- 2. Datos maestros minimos
INSERT INTO verificacion
SELECT 2, 'Roles registrados', COUNT(*), '>= 3', CASE WHEN COUNT(*) >= 3 THEN 'OK' ELSE 'FALLO' END FROM roles;
INSERT INTO verificacion
SELECT 3, 'Usuarios registrados', COUNT(*), '>= 1', CASE WHEN COUNT(*) >= 1 THEN 'OK' ELSE 'FALLO' END FROM usuarios;
INSERT INTO verificacion
SELECT 4, 'Habitaciones registradas', COUNT(*), '>= 1', CASE WHEN COUNT(*) >= 1 THEN 'OK' ELSE 'FALLO' END FROM habitaciones;

-- 3. Volumen de las tablas transaccionales (informativo)
INSERT INTO verificacion SELECT 5, 'Reservas', COUNT(*), 'informativo', 'OK' FROM reservas;
INSERT INTO verificacion SELECT 6, 'Pagos', COUNT(*), 'informativo', 'OK' FROM pagos;
INSERT INTO verificacion SELECT 7, 'Estancias', COUNT(*), 'informativo', 'OK' FROM estancias;
INSERT INTO verificacion SELECT 8, 'Comprobantes', COUNT(*), 'informativo', 'OK' FROM comprobantes;

-- 4. Integridad referencial de reservas, pagos y estancias
INSERT INTO verificacion
SELECT 9, 'Reservas sin cliente existente', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM reservas r LEFT JOIN usuarios u ON u.id_usuario = r.id_cliente WHERE u.id_usuario IS NULL;
INSERT INTO verificacion
SELECT 10, 'Pagos sin reserva existente', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM pagos p LEFT JOIN reservas r ON r.id_reserva = p.id_reserva WHERE r.id_reserva IS NULL;
INSERT INTO verificacion
SELECT 11, 'Estancias sin reserva existente', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM estancias e LEFT JOIN reservas r ON r.id_reserva = e.id_reserva WHERE r.id_reserva IS NULL;
INSERT INTO verificacion
SELECT 12, 'Comprobantes sin pago existente', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM comprobantes c LEFT JOIN pagos p ON p.id_pago = c.id_pago WHERE p.id_pago IS NULL;

-- 5. Reglas de negocio que la copia debe conservar
INSERT INTO verificacion
SELECT 13, 'Reservas con salida no posterior a la entrada', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM reservas WHERE fecha_checkout <= fecha_checkin;
INSERT INTO verificacion
SELECT 14, 'Codigos de reserva duplicados', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM (SELECT codigo_reserva FROM reservas GROUP BY codigo_reserva HAVING COUNT(*) > 1) d;
INSERT INTO verificacion
SELECT 15, 'Pagos con importe no positivo', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM pagos WHERE monto <= 0;
INSERT INTO verificacion
SELECT 16, 'Comprobantes cuyo total difiere de su pago', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM comprobantes c JOIN pagos p ON p.id_pago = c.id_pago WHERE c.total <> p.monto;
INSERT INTO verificacion
SELECT 17, 'Estancias con salida anterior a la entrada', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM estancias WHERE fecha_hora_checkout IS NOT NULL AND fecha_hora_checkout < fecha_hora_checkin;
INSERT INTO verificacion
SELECT 18, 'Reservas finalizadas sin estancia cerrada', COUNT(*), '0', CASE WHEN COUNT(*) = 0 THEN 'OK' ELSE 'FALLO' END
FROM reservas r LEFT JOIN estancias e ON e.id_reserva = r.id_reserva
WHERE r.estado = 'FINALIZADA' AND (e.id_estancia IS NULL OR e.fecha_hora_checkout IS NULL);

SELECT orden AS "#", control, valor, esperado, resultado FROM verificacion ORDER BY orden;

SELECT COUNT(*) FILTER (WHERE resultado = 'OK') AS controles_ok,
       COUNT(*) FILTER (WHERE resultado <> 'OK') AS controles_con_fallo
FROM verificacion;

DO $$
DECLARE
    fallos INT;
BEGIN
    SELECT COUNT(*) INTO fallos FROM verificacion WHERE resultado <> 'OK';
    IF fallos > 0 THEN
        RAISE EXCEPTION 'La copia restaurada no supero % control(es) de consistencia', fallos;
    END IF;
END $$;
