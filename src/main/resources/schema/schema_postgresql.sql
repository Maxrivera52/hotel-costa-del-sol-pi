-- ============================================================================
-- Base de Datos: hotel_costa_sol_pi (PostgreSQL 15+)
-- Proyecto Integrador (PI)
-- Integrantes: Max Rivera, Miguel Suarez, Joel Cori, Piero
-- ============================================================================

-- Este archivo esta en UTF-8. Se declara para que las tildes y la "ñ" (textos y nombres de imagen como
-- PaqueteCumpleañero.jpg) se guarden bien desde cualquier consola: en Windows, psql asume WIN1252
-- cuando se ejecuta en una terminal y los guardaria danados.
SET client_encoding = 'UTF8';

DROP TABLE IF EXISTS consultas_contacto CASCADE;
DROP TABLE IF EXISTS reserva_servicios_detalle CASCADE;
DROP TABLE IF EXISTS servicios_adicionales CASCADE;
DROP TABLE IF EXISTS platos_restaurante CASCADE;
DROP TABLE IF EXISTS paquete_detalles CASCADE;
DROP TABLE IF EXISTS auditoria CASCADE;
DROP TABLE IF EXISTS comprobantes CASCADE;
DROP TABLE IF EXISTS pagos CASCADE;
DROP TABLE IF EXISTS huespedes_estancia CASCADE;
DROP TABLE IF EXISTS estancias CASCADE;
DROP TABLE IF EXISTS reservas CASCADE;
DROP TABLE IF EXISTS paquetes CASCADE;
DROP TABLE IF EXISTS bloqueos_habitacion CASCADE;
DROP TABLE IF EXISTS habitaciones CASCADE;
DROP TABLE IF EXISTS tipos_habitacion CASCADE;
DROP TABLE IF EXISTS usuarios CASCADE;
DROP TABLE IF EXISTS roles CASCADE;

-- 1. Roles
CREATE TABLE roles (
    id_rol SERIAL PRIMARY KEY,
    codigo VARCHAR(30) UNIQUE NOT NULL,
    nombre VARCHAR(50) NOT NULL
);

-- 2. Usuarios
CREATE TABLE usuarios (
    id_usuario SERIAL PRIMARY KEY,
    id_rol INT NOT NULL REFERENCES roles(id_rol),
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nombre_completo VARCHAR(150) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    telefono VARCHAR(25) NOT NULL,
    documento_tipo VARCHAR(20) DEFAULT 'DNI',
    documento_numero VARCHAR(25) UNIQUE,
    estado VARCHAR(20) DEFAULT 'ACTIVO',
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. Tipos de Habitacion
CREATE TABLE tipos_habitacion (
    id_tipo SERIAL PRIMARY KEY,
    codigo VARCHAR(30) UNIQUE NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT,
    precio_base_noche NUMERIC(10,2) NOT NULL,
    capacidad_maxima INT NOT NULL DEFAULT 2,
    imagen_url VARCHAR(255),
    activo BOOLEAN DEFAULT TRUE
);

-- 4. Habitaciones
CREATE TABLE habitaciones (
    id_habitacion SERIAL PRIMARY KEY,
    id_tipo INT NOT NULL REFERENCES tipos_habitacion(id_tipo),
    numero VARCHAR(10) UNIQUE NOT NULL,
    piso INT NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'DISPONIBLE',
    precio_por_noche NUMERIC(10,2) NOT NULL,
    observaciones VARCHAR(255),
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

-- 4.1. Bloqueos programados de habitaciones
CREATE TABLE bloqueos_habitacion (
    id_bloqueo SERIAL PRIMARY KEY,
    id_habitacion INT NOT NULL REFERENCES habitaciones(id_habitacion) ON DELETE CASCADE,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    id_usuario_registro INT REFERENCES usuarios(id_usuario),
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4.2. Paquetes Especiales y Detalles
CREATE TABLE paquetes (
    id_paquete SERIAL PRIMARY KEY,
    codigo VARCHAR(40) UNIQUE NOT NULL,
    titulo VARCHAR(120) NOT NULL,
    badge VARCHAR(40),
    precio NUMERIC(10,2) NOT NULL,
    precio_texto VARCHAR(80),
    descripcion TEXT,
    nota VARCHAR(255),
    imagen_url VARCHAR(255),
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE paquete_detalles (
    id_detalle SERIAL PRIMARY KEY,
    id_paquete INT NOT NULL REFERENCES paquetes(id_paquete) ON DELETE CASCADE,
    item VARCHAR(200) NOT NULL,
    orden INT NOT NULL DEFAULT 1
);

-- 4.3. Carta de Restaurante
CREATE TABLE platos_restaurante (
    id_plato SERIAL PRIMARY KEY,
    codigo VARCHAR(50) UNIQUE NOT NULL,
    categoria VARCHAR(30) NOT NULL,
    titulo VARCHAR(120) NOT NULL,
    descripcion TEXT,
    precio NUMERIC(10,2) NOT NULL,
    precio_texto VARCHAR(80),
    badge VARCHAR(40),
    nota VARCHAR(255),
    imagen_url VARCHAR(255),
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

-- 4.4. Servicios Adicionales
CREATE TABLE servicios_adicionales (
    id_servicio SERIAL PRIMARY KEY,
    codigo VARCHAR(40) UNIQUE NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion TEXT,
    precio NUMERIC(10,2) NOT NULL,
    unidad VARCHAR(40),
    imagen_url VARCHAR(255),
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

-- 5. Reservas
CREATE TABLE reservas (
    id_reserva SERIAL PRIMARY KEY,
    codigo_reserva VARCHAR(25) UNIQUE NOT NULL,
    id_cliente INT NOT NULL REFERENCES usuarios(id_usuario),
    id_tipo_habitacion INT NOT NULL REFERENCES tipos_habitacion(id_tipo),
    id_habitacion INT REFERENCES habitaciones(id_habitacion),
    id_paquete INT REFERENCES paquetes(id_paquete),
    fecha_checkin DATE NOT NULL,
    fecha_checkout DATE NOT NULL,
    numero_huespedes INT NOT NULL DEFAULT 1,
    solicita_factura BOOLEAN DEFAULT FALSE,
    comentarios VARCHAR(255),
    precio_alojamiento NUMERIC(10,2) NOT NULL,
    precio_servicios_extra NUMERIC(10,2) DEFAULT 0.00,
    monto_total NUMERIC(10,2) NOT NULL,
    estado VARCHAR(25) DEFAULT 'PENDIENTE',
    origen VARCHAR(20) DEFAULT 'WEB',
    clave_idempotencia VARCHAR(64) UNIQUE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 5.1. Detalle de Servicios Adicionales Contratados en la Reserva
CREATE TABLE reserva_servicios_detalle (
    id_detalle SERIAL PRIMARY KEY,
    id_reserva INT NOT NULL REFERENCES reservas(id_reserva) ON DELETE CASCADE,
    id_servicio INT NOT NULL REFERENCES servicios_adicionales(id_servicio),
    cantidad INT NOT NULL DEFAULT 1,
    precio_unitario NUMERIC(10,2) NOT NULL,
    subtotal NUMERIC(10,2) NOT NULL
);

-- 5.2. Consultas y Solicitudes de Contacto
CREATE TABLE consultas_contacto (
    id_consulta SERIAL PRIMARY KEY,
    nombre_completo VARCHAR(150) NOT NULL,
    email VARCHAR(120) NOT NULL,
    telefono VARCHAR(30) NOT NULL,
    id_tipo_habitacion INT REFERENCES tipos_habitacion(id_tipo),
    id_paquete INT REFERENCES paquetes(id_paquete),
    fecha_checkin DATE,
    fecha_checkout DATE,
    numero_huespedes INT DEFAULT 1,
    mensaje TEXT,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 6. Estancias Check-in / Check-out
CREATE TABLE estancias (
    id_estancia SERIAL PRIMARY KEY,
    id_reserva INT UNIQUE NOT NULL REFERENCES reservas(id_reserva) ON DELETE CASCADE,
    fecha_hora_checkin TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_hora_checkout TIMESTAMP,
    llave_asignada VARCHAR(30) NOT NULL,
    consumos_adicionales NUMERIC(10,2) DEFAULT 0.00,
    observaciones VARCHAR(255),
    id_recepcionista_checkin INT REFERENCES usuarios(id_usuario),
    id_recepcionista_checkout INT REFERENCES usuarios(id_usuario)
);

-- 6.1. Huespedes y Acompanantes de Estancia
CREATE TABLE huespedes_estancia (
    id_huesped_estancia SERIAL PRIMARY KEY,
    id_estancia INT NOT NULL REFERENCES estancias(id_estancia) ON DELETE CASCADE,
    nombre_completo VARCHAR(150) NOT NULL,
    documento_tipo VARCHAR(20) DEFAULT 'DNI',
    documento_numero VARCHAR(25) NOT NULL,
    es_titular BOOLEAN DEFAULT FALSE
);

-- 7. Pagos y Verificacion de Vouchers
CREATE TABLE pagos (
    id_pago SERIAL PRIMARY KEY,
    id_reserva INT NOT NULL REFERENCES reservas(id_reserva) ON DELETE CASCADE,
    monto NUMERIC(10,2) NOT NULL,
    metodo_pago VARCHAR(40) NOT NULL,
    numero_operacion VARCHAR(50),
    comprobante_voucher VARCHAR(150),
    estado_pago VARCHAR(25) DEFAULT 'VERIFICADO',
    id_recepcionista INT REFERENCES usuarios(id_usuario),
    fecha_pago TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 7.1. Comprobantes de pago emitidos (Boleta de Venta / Factura)
-- Cada pago verificado genera un comprobante. Se guarda una copia de los datos del receptor y de los
-- importes (los precios incluyen IGV 18%) para que el PDF pueda regenerarse identico en cualquier momento.
CREATE TABLE comprobantes (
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

-- 8. Bitacora de Auditoria y Seguridad
CREATE TABLE auditoria (
    id_auditoria SERIAL PRIMARY KEY,
    id_usuario INT REFERENCES usuarios(id_usuario),
    modulo VARCHAR(40) NOT NULL,
    accion VARCHAR(50) NOT NULL,
    descripcion TEXT NOT NULL,
    ip_address VARCHAR(45) DEFAULT '127.0.0.1',
    fecha_hora TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_reservas_hab_fechas ON reservas (id_habitacion, estado, fecha_checkin, fecha_checkout);
CREATE INDEX idx_reservas_tipo_fechas ON reservas (id_tipo_habitacion, estado, fecha_checkin, fecha_checkout);
CREATE INDEX idx_pagos_operacion ON pagos (numero_operacion);
-- Un mismo numero de operacion bancaria no puede registrarse dos veces (RN07). Los pagos en
-- ventanilla sin numero de operacion se guardan como 'OP-DIRECTO' y quedan fuera de la restriccion.
CREATE UNIQUE INDEX uq_pagos_numero_operacion ON pagos (LOWER(TRIM(numero_operacion)))
    WHERE numero_operacion IS NOT NULL AND TRIM(numero_operacion) <> '' AND numero_operacion <> 'OP-DIRECTO';
CREATE INDEX idx_comprobantes_reserva ON comprobantes (id_reserva);
CREATE INDEX idx_bloqueos_hab_fechas ON bloqueos_habitacion (id_habitacion, activo, fecha_inicio, fecha_fin);
CREATE INDEX idx_paquete_detalles_paquete ON paquete_detalles (id_paquete, orden);
CREATE INDEX idx_reserva_servicios_reserva ON reserva_servicios_detalle (id_reserva);
CREATE INDEX idx_consultas_estado_fecha ON consultas_contacto (estado, fecha_creacion DESC);

-- ============================================================================
-- Datos Iniciales (Seed Data)
-- Passwords: 'admin123' / 'recep123' / 'client123' / 'piero123' (BCrypt 12 rounds)
-- ============================================================================
INSERT INTO roles (codigo, nombre) VALUES
('ROLE_ADMIN', 'Administrador General'),
('ROLE_RECEPCION', 'Recepcionista'),
('ROLE_CLIENTE', 'Cliente Huesped');

INSERT INTO usuarios (id_rol, username, password_hash, nombre_completo, email, telefono, documento_tipo, documento_numero, estado) VALUES
(1, 'admin', '$2a$12$lbJ4rIsfdo7x4DvPQvKRtuPcAf4xUwbQCy.MRHCVH9Lpb3UjBYnzu', 'Max Rivera Moran', 'maxrivera938@gmail.com', '987654321', 'DNI', '70112233', 'ACTIVO'),
(2, 'recepcion', '$2a$12$IzaoiZyWJSkwjKrfsH7h.u5ljPnAPJVVmqrSNyIUDyZQG/rWDCdUi', 'Miguel Angel Suarez', 'miguelperdom543@gmail.com', '987654322', 'DNI', '70223344', 'ACTIVO'),
(3, 'cliente', '$2a$12$LCVwpwOsLhVFDkt1IpyAhOZ34FsB9BDFxqJ4nwwxRAWlzmD6Cmc5y', 'Joel Cori Alarcon', 'joelcori1996@gmail.com', '987654323', 'DNI', '70334455', 'ACTIVO'),
(3, 'piero', '$2a$12$2LEtn59gvfQI.0MTevJflur/7FcG3Rc0XZ7aXtmEAmRWni7/11AvC', 'Piero', 'piero_123aqp@hotmail.com', '987654324', 'DNI', '70445566', 'ACTIVO');

INSERT INTO tipos_habitacion (codigo, nombre, descripcion, precio_base_noche, capacidad_maxima, imagen_url) VALUES
('simple', 'Habitacion Simple Confort', 'Ideal para viajeros individuales y estadias de negocios ejecutivas.', 120.00, 1, 'habitacionstandar.png'),
('matrimonial', 'Habitacion Matrimonial Deluxe', 'Cama King Size, aire acondicionado, smart TV y vista panoramica.', 180.00, 2, 'habitaciondeluxe.jpg'),
('doble', 'Habitacion Doble Twin', 'Dos camas de plaza y media, escritorio de trabajo y bano privado.', 220.00, 3, 'habitaciondeluxe.jpg'),
('suite_jr', 'Suite Junior Costa del Sol', 'Sala de estar independiente, frigobar surtido y tina de hidromasaje.', 320.00, 2, 'suitejunior.jpg'),
('suite_pres', 'Suite Presidencial Real', 'Maximo confort con terraza privada, jacuzzi, comedor y vistas exclusivas.', 550.00, 4, 'suitepresidencial.jpg');

INSERT INTO habitaciones (id_tipo, numero, piso, estado, precio_por_noche, observaciones) VALUES
(1, '101', 1, 'DISPONIBLE', 120.00, 'Frente al jardin interior'),
(1, '102', 1, 'OCUPADA', 120.00, 'Huesped con salida programada'),
(2, '201', 2, 'DISPONIBLE', 180.00, 'Cama King, balcon este'),
(2, '202', 2, 'MANTENIMIENTO', 180.00, 'Revision de aire acondicionado'),
(3, '203', 2, 'DISPONIBLE', 220.00, 'Dos camas Twin, iluminacion natural'),
(3, '301', 3, 'DISPONIBLE', 220.00, 'Piso silencioso para familias'),
(4, '401', 4, 'OCUPADA', 320.00, 'Suite Junior ocupada por reserva ejecutiva'),
(4, '402', 4, 'DISPONIBLE', 320.00, 'Equipada con hidromasaje'),
(5, '501', 5, 'DISPONIBLE', 550.00, 'Suite Presidencial con terraza VIP');

INSERT INTO bloqueos_habitacion (id_habitacion, fecha_inicio, fecha_fin, motivo, activo, id_usuario_registro) VALUES
(4, CURRENT_DATE + 10, CURRENT_DATE + 12, 'Mantenimiento preventivo programado de aire acondicionado', TRUE, 1);

INSERT INTO paquetes (codigo, titulo, badge, precio, precio_texto, descripcion, nota, imagen_url, activo) VALUES
('matrimonial', 'Paquete Matrimonial', 'Romántico', 850.00, 'Desde S/. 850 por pareja', 'Escapada romántica de lujo en Suite Presidencial con cena, champagne y spa para parejas.', '* Reserva con mínimo 7 días de anticipación.', 'PaqueteMatrimonial.jpg', TRUE),
('familiar', 'Paquete Familiar', 'Familia', 620.00, 'Desde S/. 620 por familia', 'Estadía familiar con acceso libre a piscina, desayunos buffet y tour arqueológico guiado.', '* Válido para grupos de hasta 4 personas. Cargo adicional por persona extra.', 'PaqueteFamiliar.jpg', TRUE),
('cumpleanos', 'Paquete Cumpleaños', 'Celebración', 490.00, 'Desde S/. 490 por persona', 'Celebración inolvidable en Habitación Deluxe con torta personalizada y decoración temática.', '* Disponible solo en la fecha de cumpleaños (se solicita DNI).', 'PaqueteCumpleañero.jpg', TRUE),
('eventos', 'Paquete Eventos', 'Corporativo', 1200.00, 'Desde S/. 1,200 por evento', 'Salón equipado para conferencias o recepciones con audio, video, coffee break y almuerzo ejecutivo.', '* Precio por evento de 8 horas. Consultar tarifas por día completo.', 'PaqueteEventos.jpg', TRUE);

INSERT INTO paquete_detalles (id_paquete, item, orden) VALUES
(1, '2 noches en Suite Presidencial', 1),
(1, 'Cena romántica para 2 personas', 2),
(1, 'Botella de champagne de bienvenida', 3),
(1, 'Decoración floral del cuarto', 4),
(1, 'Sesión de spa (60 min por persona)', 5),
(1, 'Desayuno buffet incluido', 6),
(2, '2 noches en habitación familiar (4 personas)', 1),
(2, 'Acceso libre a piscina y áreas recreativas', 2),
(2, 'Desayuno buffet incluido para todos', 3),
(2, 'Tour guiado a sitios arqueológicos', 4),
(2, 'Kit de bienvenida para niños', 5),
(2, 'Check-out extendido hasta las 2:00 pm', 6),
(3, '1 noche en habitación Deluxe', 1),
(3, 'Torta de cumpleaños personalizada', 2),
(3, 'Decoración temática del cuarto', 3),
(3, 'Cóctel de bienvenida', 4),
(3, 'Desayuno especial en la habitación', 5),
(3, 'Tarjeta de felicitación del hotel', 6),
(4, 'Salón de eventos para hasta 100 personas', 1),
(4, 'Equipo audiovisual (proyector, pantalla, micrófonos)', 2),
(4, 'Coffee break (mañana y tarde)', 3),
(4, 'Almuerzo ejecutivo para todos los asistentes', 4),
(4, 'Estacionamiento gratuito', 5),
(4, 'Coordinador de eventos asignado', 6);

INSERT INTO platos_restaurante (codigo, categoria, titulo, descripcion, precio, precio_texto, badge, nota, imagen_url, activo) VALUES
('desayuno-americano', 'desayuno', 'Desayuno Americano', 'Huevos preparados al gusto (fritos, revueltos o en tortilla), tocino crocante, tostadas con mantequilla y mermelada, jugo de naranja recién exprimido y café o té a elección.', 38.00, 'S/. 38.00 por persona', 'Desayuno', '* Servido de 6:30 am a 10:00 am. Consultar opción sin gluten.', 'DesayunoAmericano.jpg', TRUE),
('buffet-continental', 'desayuno', 'Buffet Continental', 'Estación libre de panes artesanales, frutas de temporada, yogures, cereales, embutidos, quesos y una selección de bebidas calientes y jugos naturales.', 55.00, 'S/. 55.00 por persona', 'Desayuno', '* Precio incluye acceso ilimitado a la estación de buffet.', 'Inicio.jpg', TRUE),
('almuerzo-ejecutivo', 'almuerzo', 'Almuerzo Ejecutivo', 'Menú de tres tiempos que varía cada día: entrada del día, plato de fondo a elección entre carne, pollo o pescado, postre casero y bebida incluida.', 45.00, 'S/. 45.00 por persona', 'Almuerzo', '* Disponible de lunes a viernes de 12:00 pm a 3:00 pm.', 'AlmuerzoEjecutivo.jpg', TRUE),
('causa-nortena', 'almuerzo', 'Causa a la Norteña', 'Causa de papa amarilla sazonada con ají amarillo, rellena de una generosa porción de mariscos frescos y coronada con salsa criolla.', 32.00, 'S/. 32.00 por porción', 'Almuerzo', '* Plato bandera de la cocina norteña, preparado el mismo día.', 'piscina.jpg', TRUE),
('cena-carta', 'cena', 'Cena a la Carta', 'Selección premium de carnes, pescados y mariscos preparados al momento por nuestro chef, acompañados de guarniciones de temporada.', 65.00, 'Desde S/. 65.00 por persona', 'Cena', '* Precio varía según el corte o pescado elegido. Consultar carta completa en sala.', 'CenaAlaCarta.jpg', TRUE),
('cena-romantica', 'cena', 'Cena Romántica', 'Menú especial para parejas que incluye entrada compartida, plato principal a elección, postre para compartir y una copa de vino por persona, en un ambiente íntimo con velas.', 180.00, 'S/. 180.00 (para 2 personas)', 'Cena', '* Reserva con al menos 24 horas de anticipación.', 'suitepresidencial.jpg', TRUE);

INSERT INTO servicios_adicionales (codigo, nombre, descripcion, precio, unidad, imagen_url, activo) VALUES
('restaurante', 'Restaurante Gourmet', 'Buffet internacional y platos típicos preparados por los mejores chefs.', 80.00, 'servicio', 'restaurant.png', TRUE),
('spa', 'Spa & Bienestar', 'Masajes, sauna y tratamientos de relajación para renovar energías.', 150.00, 'sesión', 'spa.png', TRUE),
('laptop', 'Alquiler de laptops', 'Laptops con Windows 11, Office y WiFi incluido. Ideal para viajeros de negocios.', 45.00, 'día', 'Laptop.png', TRUE),
('sala_juntas', 'Sala de juntas', 'Espacio equipado con proyector, pizarra, café y agua. Capacidad hasta 12 personas.', 120.00, 'hora', 'juntas.jpg', TRUE),
('lavanderia', 'Lavandería & tintorería', 'Lavado, secado y planchado express. Devolución en menos de 12 horas.', 25.00, 'prenda', 'lavanderia.jpg', TRUE),
('traslado_aeropuerto', 'Traslado al aeropuerto', 'Transporte privado ida o vuelta al aeropuerto internacional de Chiclayo.', 65.00, 'viaje', 'traslado.png', TRUE);

INSERT INTO reservas (codigo_reserva, id_cliente, id_tipo_habitacion, id_habitacion, id_paquete, fecha_checkin, fecha_checkout, numero_huespedes, solicita_factura, comentarios, precio_alojamiento, precio_servicios_extra, monto_total, estado, origen) VALUES
('WYN-2026-A102BC', 3, 1, 2, NULL, CURRENT_DATE - 1, CURRENT_DATE + 1, 1, TRUE, 'Viaje corporativo ejecutivo', 240.00, 0.00, 240.00, 'CHECK_IN', 'WEB'),
('WYN-2026-D401EF', 4, 4, 7, NULL, CURRENT_DATE, CURRENT_DATE + 3, 2, TRUE, 'Aniversario con vista panoramica', 960.00, 80.00, 1040.00, 'CHECK_IN', 'RECEPCION'),
('WYN-2026-P201GH', 3, 2, 3, NULL, CURRENT_DATE + 2, CURRENT_DATE + 5, 2, FALSE, 'Llegada en vuelo nocturno', 540.00, 0.00, 540.00, 'CONFIRMADA', 'WEB'),
('WYN-2026-X501JK', 4, 5, NULL, NULL, CURRENT_DATE + 4, CURRENT_DATE + 6, 3, TRUE, 'Requiere recojo aeropuerto', 1100.00, 120.00, 1220.00, 'PENDIENTE', 'WEB');

INSERT INTO reserva_servicios_detalle (id_reserva, id_servicio, cantidad, precio_unitario, subtotal) VALUES
(2, 1, 1, 80.00, 80.00),
(4, 4, 1, 120.00, 120.00);

INSERT INTO consultas_contacto (nombre_completo, email, telefono, id_tipo_habitacion, id_paquete, fecha_checkin, fecha_checkout, numero_huespedes, mensaje, estado) VALUES
('Carlos Mendoza Paredes', 'cmendoza@empresa.pe', '944112233', 4, 4, CURRENT_DATE + 15, CURRENT_DATE + 17, 12, 'Solicitamos cotización corporativa para directorio en Chiclayo.', 'PENDIENTE');

INSERT INTO estancias (id_reserva, llave_asignada, consumos_adicionales, observaciones, id_recepcionista_checkin) VALUES
(1, 'KEY-RFID-102A', 35.00, 'Huesped instalado sin novedades', 2),
(2, 'KEY-RFID-401B', 80.00, 'Amenidades VIP entregadas en Suite Junior', 2);

INSERT INTO huespedes_estancia (id_estancia, nombre_completo, documento_tipo, documento_numero, es_titular) VALUES
(1, 'Joel Cori Alarcon', 'DNI', '70334455', TRUE),
(2, 'Piero', 'DNI', '70445566', TRUE),
(2, 'Maria Elena Ramos', 'DNI', '45678912', FALSE);

INSERT INTO pagos (id_reserva, monto, metodo_pago, numero_operacion, comprobante_voucher, estado_pago, id_recepcionista) VALUES
(1, 240.00, 'TARJETA_CREDITO', 'OP-908123', 'VOUCHER-102.pdf', 'VERIFICADO', 2),
(2, 1040.00, 'TRANSFERENCIA_BANCARIA', 'BCP-445512', 'VOUCHER-401.pdf', 'VERIFICADO', 2),
(3, 540.00, 'YAPE_PLIN', 'YP-778899', 'VOUCHER-201.png', 'VERIFICADO', 2);

INSERT INTO comprobantes (id_pago, id_reserva, tipo, serie, numero, receptor_nombre, receptor_documento_tipo, receptor_documento_numero, descripcion, valor_venta, igv, total, id_usuario_emisor) VALUES
(1, 1, 'BOLETA', 'B001', 1, 'Joel Cori Alarcon', 'DNI', '70334455', 'Servicio de hospedaje - Reserva WYN-2026-A102BC - Habitacion Simple Confort', 203.39, 36.61, 240.00, 2),
(2, 2, 'BOLETA', 'B001', 2, 'Piero', 'DNI', '70445566', 'Servicio de hospedaje - Reserva WYN-2026-D401EF - Suite Junior Costa del Sol', 881.36, 158.64, 1040.00, 2),
(3, 3, 'BOLETA', 'B001', 3, 'Joel Cori Alarcon', 'DNI', '70334455', 'Servicio de hospedaje - Reserva WYN-2026-P201GH - Habitacion Matrimonial Deluxe', 457.63, 82.37, 540.00, 2);

INSERT INTO auditoria (id_usuario, modulo, accion, descripcion, ip_address) VALUES
(1, 'SEGURIDAD', 'INIT_SYSTEM', 'Inicializacion del sistema y carga de datos iniciales', '127.0.0.1'),
(2, 'RECEPCION', 'CHECK_IN', 'Check-in registrado para reserva WYN-2026-A102BC en habitacion 102', '192.168.1.15'),
(2, 'RECEPCION', 'VERIFICAR_PAGO', 'Pago verificado por S/ 1040.00 para reserva WYN-2026-D401EF', '192.168.1.15');
