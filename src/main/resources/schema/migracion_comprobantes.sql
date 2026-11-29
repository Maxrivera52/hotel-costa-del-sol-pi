-- ============================================================================
-- Migracion: comprobantes de pago almacenados (Boleta de Venta / Factura)
-- Para bases de datos ya existentes. NO borra datos y puede ejecutarse mas de una vez.
--
--   psql -U postgres -d hotel_costa_sol_pi -f migracion_comprobantes.sql
--
-- (Una instalacion nueva no la necesita: schema_postgresql.sql ya incluye todo.)
-- ============================================================================

CREATE TABLE IF NOT EXISTS comprobantes (
    id_comprobante SERIAL PRIMARY KEY,
    id_pago INT NOT NULL UNIQUE REFERENCES pagos(id_pago) ON DELETE CASCADE,
    id_reserva INT NOT NULL REFERENCES reservas(id_reserva) ON DELETE CASCADE,
    tipo VARCHAR(10) NOT NULL CHECK (tipo IN ('BOLETA', 'FACTURA')),
    serie VARCHAR(4) NOT NULL,
    numero INT NOT NULL,
    receptor_nombre VARCHAR(150) NOT NULL,
    receptor_documento_tipo VARCHAR(20) NOT NULL,
    receptor_documento_numero VARCHAR(25) NOT NULL,
    receptor_direccion VARCHAR(200),
    descripcion VARCHAR(255) NOT NULL,
    valor_venta NUMERIC(10,2) NOT NULL,
    igv NUMERIC(10,2) NOT NULL,
    total NUMERIC(10,2) NOT NULL,
    id_usuario_emisor INT REFERENCES usuarios(id_usuario),
    fecha_emision TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_comprobantes_serie_numero UNIQUE (serie, numero)
);

CREATE INDEX IF NOT EXISTS idx_comprobantes_reserva ON comprobantes (id_reserva);

-- Los pagos verificados registrados antes de esta migracion reciben su Boleta de Venta
-- (a nombre del cliente titular de la reserva), numerada a continuacion de las ya existentes.
INSERT INTO comprobantes (id_pago, id_reserva, tipo, serie, numero, receptor_nombre,
                          receptor_documento_tipo, receptor_documento_numero, descripcion,
                          valor_venta, igv, total, id_usuario_emisor, fecha_emision)
SELECT p.id_pago,
       p.id_reserva,
       'BOLETA',
       'B001',
       COALESCE((SELECT MAX(c.numero) FROM comprobantes c WHERE c.serie = 'B001'), 0)
           + ROW_NUMBER() OVER (ORDER BY p.fecha_pago, p.id_pago),
       u.nombre_completo,
       COALESCE(NULLIF(TRIM(u.documento_tipo), ''), 'DNI'),
       COALESCE(NULLIF(TRIM(u.documento_numero), ''), 'SIN DOCUMENTO'),
       LEFT('Servicio de hospedaje - Reserva ' || r.codigo_reserva || ' - ' || th.nombre, 255),
       ROUND(p.monto / 1.18, 2),
       p.monto - ROUND(p.monto / 1.18, 2),
       p.monto,
       p.id_recepcionista,
       COALESCE(p.fecha_pago, CURRENT_TIMESTAMP)
FROM pagos p
JOIN reservas r ON p.id_reserva = r.id_reserva
JOIN usuarios u ON r.id_cliente = u.id_usuario
JOIN tipos_habitacion th ON r.id_tipo_habitacion = th.id_tipo
WHERE p.estado_pago = 'VERIFICADO'
  AND NOT EXISTS (SELECT 1 FROM comprobantes c WHERE c.id_pago = p.id_pago);

-- Un mismo numero de operacion bancaria no puede registrarse dos veces (RN07).
-- Si esta sentencia falla es porque ya existen pagos con el numero de operacion repetido:
-- corrijalos y vuelva a ejecutar el script (lo anterior ya queda aplicado).
CREATE UNIQUE INDEX IF NOT EXISTS uq_pagos_numero_operacion ON pagos (LOWER(TRIM(numero_operacion)))
    WHERE numero_operacion IS NOT NULL AND TRIM(numero_operacion) <> '' AND numero_operacion <> 'OP-DIRECTO';
