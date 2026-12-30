-- =====================================================================
--  LABORATORIO 2 - Grupo 4: datos de prueba espaciales
--  Se ejecuta DESPUÉS de data.sql (Laboratorio 1) sin modificarlo.
--  Coordenadas aproximadas. ST_MakePoint(longitud, latitud).
-- =====================================================================

-- 1. LIMPIEZA DE LAS TABLAS NUEVAS Y REINICIO DE ID SERIAL
--    (data.sql ya vació alojamiento, por eso distancia_poi también quedó vacía)
TRUNCATE TABLE distancia_poi, punto_interes, categoria_poi, zona_restringida, barrio RESTART IDENTITY CASCADE^;


-- 2. TABLA: barrio (polígonos aproximados, formato WKT: POLYGON((lon lat, ...)) cerrado)

INSERT INTO barrio (nombre, comuna, geom) VALUES
('Renaca', 'Vina del Mar', ST_GeomFromText('POLYGON((-71.560 -32.985, -71.530 -32.985, -71.530 -32.955, -71.560 -32.955, -71.560 -32.985))', 4326)),
('Vina Norte (Las Salinas - Acapulco)', 'Vina del Mar', ST_GeomFromText('POLYGON((-71.565 -33.018, -71.535 -33.018, -71.535 -32.985, -71.565 -32.985, -71.565 -33.018))', 4326)),
('Vina Centro', 'Vina del Mar', ST_GeomFromText('POLYGON((-71.565 -33.035, -71.535 -33.035, -71.535 -33.018, -71.565 -33.018, -71.565 -33.035))', 4326)),
('Recreo', 'Vina del Mar', ST_GeomFromText('POLYGON((-71.595 -33.045, -71.565 -33.045, -71.565 -33.020, -71.595 -33.020, -71.595 -33.045))', 4326)),
('Cerros Alegre y Concepcion', 'Valparaiso', ST_GeomFromText('POLYGON((-71.6340 -33.0400, -71.6300 -33.0410, -71.6230 -33.0440, -71.6230 -33.0500, -71.6340 -33.0500, -71.6340 -33.0400))', 4326)),
('Plan de Valparaiso', 'Valparaiso', ST_GeomFromText('POLYGON((-71.6300 -33.0385, -71.6100 -33.0420, -71.6000 -33.0430, -71.6000 -33.0480, -71.6150 -33.0470, -71.6230 -33.0440, -71.6300 -33.0410, -71.6300 -33.0385))', 4326)),
('Cerro Bellavista', 'Valparaiso', ST_GeomFromText('POLYGON((-71.6230 -33.0440, -71.6150 -33.0470, -71.6000 -33.0480, -71.6000 -33.0520, -71.6230 -33.0520, -71.6230 -33.0440))', 4326)),
('Santiago Centro', 'Santiago', ST_GeomFromText('POLYGON((-70.665 -33.452, -70.635 -33.452, -70.635 -33.432, -70.665 -33.432, -70.665 -33.452))', 4326)),
('Providencia', 'Providencia', ST_GeomFromText('POLYGON((-70.635 -33.440, -70.600 -33.440, -70.600 -33.415, -70.635 -33.415, -70.635 -33.440))', 4326)),
('Pucon Centro', 'Pucon', ST_GeomFromText('POLYGON((-71.990 -39.295, -71.935 -39.295, -71.935 -39.265, -71.990 -39.265, -71.990 -39.295))', 4326))^;


-- 3. TABLA: zona_restringida (normativa municipal de arriendo de corto plazo)

INSERT INTO zona_restringida (nombre, comuna, normativa, geom) VALUES
('Zona Tipica Cerros Alegre y Concepcion', 'Valparaiso', 'Ordenanza de proteccion de barrios patrimoniales (ejemplo)',
 ST_GeomFromText('POLYGON((-71.6300 -33.0445, -71.6240 -33.0445, -71.6240 -33.0400, -71.6300 -33.0400, -71.6300 -33.0445))', 4326)),
('Borde costero Caleta Abarca', 'Vina del Mar', 'Ordenanza de uso de suelo residencial (ejemplo)',
 ST_GeomFromText('POLYGON((-71.5660 -33.0230, -71.5610 -33.0230, -71.5610 -33.0190, -71.5660 -33.0190, -71.5660 -33.0230))', 4326)),
('Barrio Lastarria', 'Santiago', 'Zona tipica con restriccion de arriendo turistico (ejemplo)',
 ST_GeomFromText('POLYGON((-70.6420 -33.4400, -70.6370 -33.4400, -70.6370 -33.4360, -70.6420 -33.4360, -70.6420 -33.4400))', 4326))^;


-- 4. TABLA: categoria_poi

INSERT INTO categoria_poi (nombre) VALUES ('METRO'), ('PLAYA'), ('MUSEO')^;


-- 5. TABLA: punto_interes
--    (al insertar, el trigger trg_distancias_poi recalcula las distancias)

INSERT INTO punto_interes (nombre, id_categoria, ubicacion) VALUES
('Estacion Miramar', 1, ST_SetSRID(ST_MakePoint(-71.5590, -33.0235), 4326)),
('Estacion Vina del Mar', 1, ST_SetSRID(ST_MakePoint(-71.5530, -33.0258), 4326)),
('Estacion Hospital', 1, ST_SetSRID(ST_MakePoint(-71.5470, -33.0270), 4326)),
('Estacion Recreo', 1, ST_SetSRID(ST_MakePoint(-71.5770, -33.0310), 4326)),
('Estacion Bellavista', 1, ST_SetSRID(ST_MakePoint(-71.6200, -33.0450), 4326)),
('Estacion Puerto', 1, ST_SetSRID(ST_MakePoint(-71.6290, -33.0365), 4326)),
('Metro Universidad de Chile', 1, ST_SetSRID(ST_MakePoint(-70.6513, -33.4446), 4326)),
('Metro Baquedano', 1, ST_SetSRID(ST_MakePoint(-70.6343, -33.4372), 4326)),
('Metro Pedro de Valdivia', 1, ST_SetSRID(ST_MakePoint(-70.6146, -33.4255), 4326)),
('Playa Acapulco', 2, ST_SetSRID(ST_MakePoint(-71.5530, -33.0130), 4326)),
('Playa Caleta Abarca', 2, ST_SetSRID(ST_MakePoint(-71.5640, -33.0215), 4326)),
('Playa Las Salinas', 2, ST_SetSRID(ST_MakePoint(-71.5500, -32.9895), 4326)),
('Playa Renaca', 2, ST_SetSRID(ST_MakePoint(-71.5440, -32.9700), 4326)),
('Playa Grande de Pucon', 2, ST_SetSRID(ST_MakePoint(-71.9773, -39.2737), 4326)),
('Museo Fonck', 3, ST_SetSRID(ST_MakePoint(-71.5503, -33.0218), 4326)),
('Palacio Vergara', 3, ST_SetSRID(ST_MakePoint(-71.5482, -33.0278), 4326)),
('Museo Baburizza', 3, ST_SetSRID(ST_MakePoint(-71.6290, -33.0428), 4326)),
('La Sebastiana', 3, ST_SetSRID(ST_MakePoint(-71.6215, -33.0485), 4326)),
('Museo Nacional de Bellas Artes', 3, ST_SetSRID(ST_MakePoint(-70.6436, -33.4343), 4326)),
('Museo Chileno de Arte Precolombino', 3, ST_SetSRID(ST_MakePoint(-70.6522, -33.4389), 4326))^;


-- 6. UBICACIÓN DE LOS 5 ALOJAMIENTOS DEL LABORATORIO 1
--    (al actualizar, los triggers validan la zonificación y calculan las distancias)

UPDATE alojamiento SET ubicacion = ST_SetSRID(ST_MakePoint(-71.9540, -39.2820), 4326) WHERE id_alojamiento = 1^; -- Cabana en Pucon
UPDATE alojamiento SET ubicacion = ST_SetSRID(ST_MakePoint(-70.6250, -33.4330), 4326) WHERE id_alojamiento = 2^; -- Dept Centrico Stgo (Providencia)
UPDATE alojamiento SET ubicacion = ST_SetSRID(ST_MakePoint(-71.5520, -33.0170), 4326) WHERE id_alojamiento = 3^; -- Chalet Vina del Mar
UPDATE alojamiento SET ubicacion = ST_SetSRID(ST_MakePoint(-71.5420, -32.9745), 4326) WHERE id_alojamiento = 4^; -- Cabana en la playa
UPDATE alojamiento SET ubicacion = ST_SetSRID(ST_MakePoint(-70.6510, -33.4390), 4326) WHERE id_alojamiento = 5^; -- Casa en Centro de Stgo


-- 7. NUEVOS ALOJAMIENTOS CON UBICACIÓN (V Región)
--    Varios departamentos para 4 personas cerca de Viña Centro sirven para probar el precio sugerido.

INSERT INTO alojamiento (id_usuario, titulo, tipo_alojamiento, ciudad, direccion, capacidad, estadia_min, precio_noche, politica_cancel, imagen_url, ubicacion) VALUES
(1, 'Depto vista al mar en Acapulco', 'Departamento', 'Vina del Mar', 'Av. San Martin 1200', 4, 1, 65000.00, 'flexible', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5525, -33.0150), 4326)),
(1, 'Depto centrico Plaza Vergara', 'Departamento', 'Vina del Mar', 'Arlegui 450', 4, 1, 58000.00, 'moderada', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5500, -33.0250), 4326)),
(2, 'Depto moderno cerca de metro Miramar', 'Departamento', 'Vina del Mar', 'Alvarez 120', 4, 1, 60000.00, 'flexible', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5570, -33.0230), 4326)),
(2, 'Depto familiar Poblacion Vergara', 'Departamento', 'Vina del Mar', '5 Norte 800', 4, 1, 55000.00, 'moderada', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5440, -33.0270), 4326)),
(6, 'Depto Vina Centro con balcon', 'Departamento', 'Vina del Mar', 'Quinta 250', 4, 1, 62000.00, 'flexible', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5520, -33.0235), 4326)),
(6, 'Casa con jardin en Renaca', 'Casa', 'Vina del Mar', 'Calle 12 de Renaca', 6, 2, 120000.00, 'estricta', 'https://images.unsplash.com/photo-1570129477492-45c003edd2be?q=80&w=1170&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5400, -32.9720), 4326)),
(1, 'Casa Recreo vista bahia', 'Casa', 'Vina del Mar', 'Av. Diego Portales 400', 6, 2, 110000.00, 'moderada', 'https://images.unsplash.com/photo-1570129477492-45c003edd2be?q=80&w=1170&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.5800, -33.0330), 4326)),
(2, 'Loft Cerro Alegre', 'Departamento', 'Valparaiso', 'Pasaje Templeman 50', 2, 1, 42000.00, 'flexible', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.6320, -33.0470), 4326)),
(6, 'Casa patrimonial Cerro Bellavista', 'Casa', 'Valparaiso', 'Ferrari 300', 6, 2, 95000.00, 'estricta', 'https://images.unsplash.com/photo-1570129477492-45c003edd2be?q=80&w=1170&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.6180, -33.0470), 4326)),
(1, 'Depto Plan de Valparaiso', 'Departamento', 'Valparaiso', 'Av. Pedro Montt 1800', 4, 1, 40000.00, 'flexible', 'https://images.unsplash.com/photo-1621080870912-2303acd36026?q=80&w=687&auto=format&fit=crop', ST_SetSRID(ST_MakePoint(-71.6200, -33.0440), 4326))^;


-- 8. RESERVAS PARA LA VISTA DE PRESIÓN TURÍSTICA
--    El precio total se calcula como noches x precio por noche.
--    Usuarios huéspedes: 3 (Diego) y 4 (Carla).

INSERT INTO reserva (id_usuario, id_alojamiento, n_huespedes, fecha_inicio, fecha_fin, estado_reserva, precio_total)
SELECT v.id_usuario, v.id_alojamiento, v.n_huespedes, v.inicio, v.fin, v.estado, a.precio_noche * (v.fin - v.inicio)
FROM (VALUES
	(3, 6, 2, CURRENT_DATE - 72, CURRENT_DATE - 69, 'FINALIZADA'),
	(4, 7, 2, CURRENT_DATE - 65, CURRENT_DATE - 62, 'FINALIZADA'),
	(3, 11, 5, CURRENT_DATE - 46, CURRENT_DATE - 43, 'FINALIZADA'),
	(4, 13, 2, CURRENT_DATE - 39, CURRENT_DATE - 36, 'FINALIZADA'),
	(3, 8, 3, CURRENT_DATE - 31, CURRENT_DATE - 28, 'FINALIZADA'),
	(4, 10, 2, CURRENT_DATE - 20, CURRENT_DATE - 13, 'FINALIZADA'),
	(3, 15, 2, CURRENT_DATE - 11, CURRENT_DATE - 7, 'FINALIZADA'),
	(4, 6, 2, CURRENT_DATE + 7, CURRENT_DATE + 12, 'CONFIRMADA'),
	(3, 11, 6, CURRENT_DATE + 15, CURRENT_DATE + 22, 'CONFIRMADA'),
	(4, 12, 4, CURRENT_DATE + 25, CURRENT_DATE + 30, 'CONFIRMADA'),
	(3, 14, 4, CURRENT_DATE + 42, CURRENT_DATE + 48, 'CONFIRMADA'),
	(4, 8, 2, CURRENT_DATE + 9, CURRENT_DATE + 13, 'CONFIRMADA')
) AS v(id_usuario, id_alojamiento, n_huespedes, inicio, fin, estado)
JOIN alojamiento a ON a.id_alojamiento = v.id_alojamiento^;

-- Pago de cada reserva nueva (las que todavía no tienen pago)
INSERT INTO pago (id_reserva, monto_pago, fecha_pago, tipo_pago)
SELECT r.id_reserva, r.precio_total, NOW(), 'TARJETA_CREDITO'
FROM reserva r
WHERE NOT EXISTS (SELECT 1 FROM pago p WHERE p.id_reserva = r.id_reserva)^;

-- Fechas ocupadas en el calendario de las reservas confirmadas nuevas
INSERT INTO calendario (id_reserva, fecha)
SELECT r.id_reserva, dia::date
FROM reserva r,
     generate_series(r.fecha_inicio, r.fecha_fin - 1, INTERVAL '1 day') AS dia
WHERE r.estado_reserva = 'CONFIRMADA'
  AND NOT EXISTS (SELECT 1 FROM calendario c WHERE c.id_reserva = r.id_reserva)^;


-- 9. LLENAR LA VISTA MATERIALIZADA DE PRESIÓN TURÍSTICA
REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio^;
