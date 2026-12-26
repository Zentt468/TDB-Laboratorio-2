--  Laboratorio 2 - Taller de Base de Datos 2-2026
--  Grupo 4: Plataforma de Arriendo de Alojamientos Turísticos

-- DATOS DE PRUEBA 
--    Zona: Viña del Mar y Valparaíso.
--    Contraseña de los usuarios: clave123

TRUNCATE TABLE resena, pago, reserva, bloqueo, tarifa_temporada, distancia_poi,
               alojamiento, punto_interes, categoria_poi, zona_restringida, barrio, usuario
RESTART IDENTITY CASCADE;

INSERT INTO usuario (nombre, email, password_hash, rol, telefono) VALUES
('Administrador',   'admin@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'ADMIN',     '+56911111111'),
('Carolina Rojas',  'carolina@alojamientos.cl', crypt('clave123', gen_salt('bf')), 'ANFITRION', '+56922222222'),
('Pedro Muñoz',     'pedro@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'ANFITRION', '+56933333333'),
('Ana Torres',      'ana@alojamientos.cl',      crypt('clave123', gen_salt('bf')), 'HUESPED',   '+56944444444'),
('Diego Soto',      'diego@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'HUESPED',   '+56955555555');

-- Barrios 
INSERT INTO barrio (nombre, comuna, geom) VALUES
('Reñaca',                    'Viña del Mar', ST_GeomFromText('POLYGON((-71.560 -32.985, -71.530 -32.985, -71.530 -32.955, -71.560 -32.955, -71.560 -32.985))', 4326)),
('Viña Norte (Las Salinas - Acapulco)', 'Viña del Mar', ST_GeomFromText('POLYGON((-71.565 -33.018, -71.535 -33.018, -71.535 -32.985, -71.565 -32.985, -71.565 -33.018))', 4326)),
('Viña Centro',               'Viña del Mar', ST_GeomFromText('POLYGON((-71.565 -33.035, -71.535 -33.035, -71.535 -33.018, -71.565 -33.018, -71.565 -33.035))', 4326)),
('Recreo',                    'Viña del Mar', ST_GeomFromText('POLYGON((-71.595 -33.045, -71.565 -33.045, -71.565 -33.020, -71.595 -33.020, -71.595 -33.045))', 4326)),
('Cerros Alegre y Concepción','Valparaíso',   ST_GeomFromText('POLYGON((-71.635 -33.050, -71.622 -33.050, -71.622 -33.039, -71.635 -33.039, -71.635 -33.050))', 4326)),
('Plan de Valparaíso',        'Valparaíso',   ST_GeomFromText('POLYGON((-71.635 -33.039, -71.605 -33.039, -71.605 -33.028, -71.635 -33.028, -71.635 -33.039))', 4326)),
('Cerro Bellavista',          'Valparaíso',   ST_GeomFromText('POLYGON((-71.622 -33.052, -71.605 -33.052, -71.605 -33.039, -71.622 -33.039, -71.622 -33.052))', 4326));

-- Zonas donde la municipalidad restringe el arriendo de corto plazo.
INSERT INTO zona_restringida (nombre, comuna, normativa, geom) VALUES
('Zona Típica Cerros Alegre y Concepción', 'Valparaíso',
 'Ordenanza de protección de barrios patrimoniales (ejemplo)',
 ST_GeomFromText('POLYGON((-71.6300 -33.0445, -71.6240 -33.0445, -71.6240 -33.0400, -71.6300 -33.0400, -71.6300 -33.0445))', 4326)),
('Borde costero Caleta Abarca', 'Viña del Mar',
 'Ordenanza de uso de suelo residencial (ejemplo)',
 ST_GeomFromText('POLYGON((-71.5660 -33.0230, -71.5610 -33.0230, -71.5610 -33.0190, -71.5660 -33.0190, -71.5660 -33.0230))', 4326));

INSERT INTO categoria_poi (nombre) VALUES ('METRO'), ('PLAYA'), ('MUSEO');

-- Puntos de interés.
INSERT INTO punto_interes (nombre, categoria_id, ubicacion) VALUES
('Estación Miramar',            1, ST_SetSRID(ST_MakePoint(-71.5590, -33.0235), 4326)),
('Estación Viña del Mar',       1, ST_SetSRID(ST_MakePoint(-71.5530, -33.0258), 4326)),
('Estación Hospital',           1, ST_SetSRID(ST_MakePoint(-71.5470, -33.0270), 4326)),
('Estación Recreo',             1, ST_SetSRID(ST_MakePoint(-71.5770, -33.0310), 4326)),
('Estación Bellavista',         1, ST_SetSRID(ST_MakePoint(-71.6200, -33.0450), 4326)),
('Estación Puerto',             1, ST_SetSRID(ST_MakePoint(-71.6290, -33.0365), 4326)),
('Playa Acapulco',              2, ST_SetSRID(ST_MakePoint(-71.5530, -33.0130), 4326)),
('Playa Caleta Abarca',         2, ST_SetSRID(ST_MakePoint(-71.5640, -33.0215), 4326)),
('Playa Las Salinas',           2, ST_SetSRID(ST_MakePoint(-71.5500, -32.9895), 4326)),
('Playa Reñaca',                2, ST_SetSRID(ST_MakePoint(-71.5440, -32.9700), 4326)),
('Museo Fonck',                 3, ST_SetSRID(ST_MakePoint(-71.5503, -33.0218), 4326)),
('Palacio Vergara',             3, ST_SetSRID(ST_MakePoint(-71.5482, -33.0278), 4326)),
('Museo Baburizza',             3, ST_SetSRID(ST_MakePoint(-71.6290, -33.0428), 4326)),
('La Sebastiana',               3, ST_SetSRID(ST_MakePoint(-71.6215, -33.0485), 4326)),
('Museo Marítimo Nacional',     3, ST_SetSRID(ST_MakePoint(-71.6320, -33.0355), 4326));

-- Alojamientos 
INSERT INTO alojamiento (anfitrion_id, titulo, descripcion, tipo, capacidad, dormitorios, banos, precio_base, direccion, ubicacion) VALUES
(2, 'Depto vista al mar en Acapulco',     'Departamento con terraza frente a la playa.',  'DEPARTAMENTO', 4, 2, 1,  65000, 'Av. San Martín 1200, Viña del Mar',   ST_SetSRID(ST_MakePoint(-71.5525, -33.0150), 4326)),
(2, 'Depto céntrico Plaza Vergara',       'A pasos de la plaza y del metro.',              'DEPARTAMENTO', 4, 2, 1,  58000, 'Arlegui 450, Viña del Mar',           ST_SetSRID(ST_MakePoint(-71.5500, -33.0250), 4326)),
(3, 'Depto moderno cerca de metro Miramar','Edificio nuevo con piscina.',                  'DEPARTAMENTO', 4, 2, 2,  60000, 'Álvarez 120, Viña del Mar',           ST_SetSRID(ST_MakePoint(-71.5570, -33.0230), 4326)),
(3, 'Studio Av. Libertad',                'Ideal para parejas.',                           'DEPARTAMENTO', 2, 1, 1,  38000, 'Av. Libertad 300, Viña del Mar',      ST_SetSRID(ST_MakePoint(-71.5545, -33.0200), 4326)),
(3, 'Depto familiar Población Vergara',    'Amplio y tranquilo.',                           'DEPARTAMENTO', 4, 2, 1,  55000, '5 Norte 800, Viña del Mar',           ST_SetSRID(ST_MakePoint(-71.5440, -33.0270), 4326)),
(2, 'Casa con jardín en Reñaca',          'Casa con quincho y estacionamiento.',           'CASA',         6, 3, 2, 120000, 'Calle 12 de Reñaca, Viña del Mar',    ST_SetSRID(ST_MakePoint(-71.5400, -32.9720), 4326)),
(3, 'Cabaña Reñaca Alto',                 'Cabaña de madera rodeada de árboles.',          'CABANA',       4, 2, 1,  70000, 'Reñaca Alto s/n, Viña del Mar',       ST_SetSRID(ST_MakePoint(-71.5350, -32.9650), 4326)),
(2, 'Depto frente a playa Reñaca',        'Vista directa al mar.',                         'DEPARTAMENTO', 4, 2, 2,  75000, 'Av. Borgoño 14500, Viña del Mar',     ST_SetSRID(ST_MakePoint(-71.5460, -32.9690), 4326)),
(3, 'Casa Recreo vista bahía',            'Vista a la bahía de Valparaíso.',               'CASA',         6, 3, 2, 110000, 'Av. Diego Portales 400, Viña del Mar',ST_SetSRID(ST_MakePoint(-71.5800, -33.0330), 4326)),
(2, 'Depto Las Salinas',                  'Cerca de la playa Las Salinas.',                'DEPARTAMENTO', 2, 1, 1,  45000, 'Jorge Montt 2000, Viña del Mar',      ST_SetSRID(ST_MakePoint(-71.5480, -32.9900), 4326)),
(3, 'Loft Cerro Alegre',                  'Loft en casona restaurada.',                    'DEPARTAMENTO', 2, 1, 1,  42000, 'Pasaje Templeman 50, Valparaíso',     ST_SetSRID(ST_MakePoint(-71.6320, -33.0470), 4326)),
(2, 'Casa patrimonial Cerro Bellavista',  'Casa antigua con vista al puerto.',             'CASA',         6, 3, 2,  95000, 'Ferrari 300, Valparaíso',             ST_SetSRID(ST_MakePoint(-71.6180, -33.0470), 4326)),
(3, 'Depto Plan de Valparaíso',           'Cerca de la Plaza Sotomayor.',                  'DEPARTAMENTO', 4, 2, 1,  40000, 'Prat 700, Valparaíso',                ST_SetSRID(ST_MakePoint(-71.6220, -33.0360), 4326)),
(2, 'Cabaña Recreo',                      'Cabaña con jardín en Recreo.',                  'CABANA',       4, 2, 1,  65000, 'Av. Recreo 1500, Viña del Mar',       ST_SetSRID(ST_MakePoint(-71.5850, -33.0380), 4326)),
(2, 'Depto Viña Centro con balcón',       'Balcón y estacionamiento.',                     'DEPARTAMENTO', 4, 2, 1,  62000, 'Quinta 250, Viña del Mar',            ST_SetSRID(ST_MakePoint(-71.5520, -33.0235), 4326));

-- Tarifas de temporada alta
INSERT INTO tarifa_temporada (alojamiento_id, nombre, fecha_inicio, fecha_fin, precio_noche) VALUES
(1,  'Temporada alta', CURRENT_DATE - 10, CURRENT_DATE + 70,  85000),
(6,  'Temporada alta', CURRENT_DATE - 10, CURRENT_DATE + 70, 160000),
(8,  'Temporada alta', CURRENT_DATE - 10, CURRENT_DATE + 70,  95000),
(9,  'Temporada alta', CURRENT_DATE - 10, CURRENT_DATE + 70, 135000),
(12, 'Temporada alta', CURRENT_DATE - 10, CURRENT_DATE + 70, 115000);

INSERT INTO bloqueo (alojamiento_id, fecha_inicio, fecha_fin, motivo) VALUES
(5, CURRENT_DATE + 20, CURRENT_DATE + 30, 'Mantención'),
(7, CURRENT_DATE + 42, CURRENT_DATE + 51, 'Uso personal del anfitrión');

-- Reservas
INSERT INTO reserva (alojamiento_id, huesped_id, fecha_inicio, fecha_fin, cantidad_huespedes, estado) VALUES
(2,  4, CURRENT_DATE - 79, CURRENT_DATE - 76, 2, 'COMPLETADA'),
(1,  5, CURRENT_DATE - 72, CURRENT_DATE - 69, 3, 'COMPLETADA'),
(6,  4, CURRENT_DATE - 65, CURRENT_DATE - 62, 5, 'COMPLETADA'),
(11, 5, CURRENT_DATE - 46, CURRENT_DATE - 43, 2, 'COMPLETADA'),
(3,  4, CURRENT_DATE - 39, CURRENT_DATE - 36, 2, 'COMPLETADA'),
(8,  5, CURRENT_DATE - 31, CURRENT_DATE - 28, 4, 'COMPLETADA'),
(13, 4, CURRENT_DATE - 20, CURRENT_DATE - 17, 2, 'COMPLETADA'),
(2,  5, CURRENT_DATE - 11, CURRENT_DATE - 7,  2, 'COMPLETADA'),
(15, 4, CURRENT_DATE - 58, CURRENT_DATE - 51, 4, 'COMPLETADA'),
(1,  4, CURRENT_DATE + 7,  CURRENT_DATE + 12, 2, 'CONFIRMADA'),
(6,  5, CURRENT_DATE + 15, CURRENT_DATE + 22, 6, 'CONFIRMADA'),
(8,  4, CURRENT_DATE + 25, CURRENT_DATE + 30, 3, 'PENDIENTE'),
(12, 5, CURRENT_DATE + 42, CURRENT_DATE + 48, 4, 'CONFIRMADA'),
(9,  4, CURRENT_DATE + 51, CURRENT_DATE + 55, 5, 'PENDIENTE'),
(3,  5, CURRENT_DATE + 9,  CURRENT_DATE + 13, 2, 'CONFIRMADA'),
(14, 5, CURRENT_DATE + 30, CURRENT_DATE + 37, 4, 'CONFIRMADA');

-- Pagos de las reservas pagadas
INSERT INTO pago (reserva_id, monto, metodo)
SELECT id, monto_total, 'TARJETA_CREDITO'
FROM reserva
WHERE estado IN ('CONFIRMADA', 'COMPLETADA');

-- Reseñas de estadías terminadas
INSERT INTO resena (reserva_id, calificacion, comentario) VALUES
(1, 5, 'Excelente ubicación, todo muy limpio.'),
(2, 4, 'Muy buena vista, el wifi era lento.'),
(3, 5, 'La casa es enorme, ideal para la familia.'),
(4, 5, 'Precioso loft, el cerro es mágico.'),
(5, 4, 'Muy cómodo y cerca del metro.'),
(7, 3, 'Bien ubicado pero algo ruidoso.');

-- Llenar la vista materializada con los datos
REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio;
