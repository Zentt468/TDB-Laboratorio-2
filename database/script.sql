-- =====================================================================
--  Laboratorio 2 - Taller de Base de Datos 2-2026
--  Grupo 4: Plataforma de Arriendo de Alojamientos Turísticos
--
--  Este script crea TODO lo necesario para la base de datos:
--    1. Extensiones (PostGIS y pgcrypto)
--    2. Tablas, relaciones y restricciones
--    3. Índices (incluye índices GIST espaciales)
--    4. Funciones y procedimientos almacenados
--    5. Triggers
--    6. Vista materializada
--    7. Datos de prueba (seeders)
--
--  Se puede ejecutar varias veces: al inicio borra lo que ya exista.
--  Sistema de coordenadas: WGS84 (SRID 4326) -> longitud, latitud.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- para guardar contraseñas con bcrypt

-- ---------------------------------------------------------------------
-- 0. Limpieza (para poder re-ejecutar el script)
-- ---------------------------------------------------------------------
DROP MATERIALIZED VIEW IF EXISTS mv_presion_turistica_barrio;
DROP TABLE IF EXISTS resena            CASCADE;
DROP TABLE IF EXISTS pago              CASCADE;
DROP TABLE IF EXISTS reserva           CASCADE;
DROP TABLE IF EXISTS bloqueo           CASCADE;
DROP TABLE IF EXISTS tarifa_temporada  CASCADE;
DROP TABLE IF EXISTS distancia_poi     CASCADE;
DROP TABLE IF EXISTS alojamiento       CASCADE;
DROP TABLE IF EXISTS punto_interes     CASCADE;
DROP TABLE IF EXISTS categoria_poi     CASCADE;
DROP TABLE IF EXISTS zona_restringida  CASCADE;
DROP TABLE IF EXISTS barrio            CASCADE;
DROP TABLE IF EXISTS usuario           CASCADE;

-- ---------------------------------------------------------------------
-- 1. TABLAS
-- ---------------------------------------------------------------------

-- Usuarios del sistema. El rol define qué rutas de la API puede usar (RBAC).
CREATE TABLE usuario (
    id             SERIAL PRIMARY KEY,
    nombre         VARCHAR(100) NOT NULL,
    email          VARCHAR(120) NOT NULL UNIQUE,
    password_hash  TEXT         NOT NULL,
    rol            VARCHAR(20)  NOT NULL CHECK (rol IN ('ADMIN', 'ANFITRION', 'HUESPED')),
    telefono       VARCHAR(20),
    creado_en      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Polígonos de barrios / sectores de las comunas.
CREATE TABLE barrio (
    id      SERIAL PRIMARY KEY,
    nombre  VARCHAR(100) NOT NULL,
    comuna  VARCHAR(100) NOT NULL,
    geom    geometry(Polygon, 4326) NOT NULL
);

-- Polígonos donde la normativa municipal restringe el arriendo turístico de corto plazo.
CREATE TABLE zona_restringida (
    id           SERIAL PRIMARY KEY,
    nombre       VARCHAR(150) NOT NULL,
    comuna       VARCHAR(100) NOT NULL,
    normativa    VARCHAR(255),
    geom         geometry(Polygon, 4326) NOT NULL
);

-- Categorías de puntos de interés (METRO, PLAYA, MUSEO, ...).
CREATE TABLE categoria_poi (
    id      SERIAL PRIMARY KEY,
    nombre  VARCHAR(50) NOT NULL UNIQUE
);

-- Puntos de interés turístico.
CREATE TABLE punto_interes (
    id            SERIAL PRIMARY KEY,
    nombre        VARCHAR(150) NOT NULL,
    categoria_id  INT NOT NULL REFERENCES categoria_poi(id),
    ubicacion     geometry(Point, 4326) NOT NULL
);

-- Alojamientos publicados por los anfitriones.
CREATE TABLE alojamiento (
    id            SERIAL PRIMARY KEY,
    anfitrion_id  INT NOT NULL REFERENCES usuario(id),
    titulo        VARCHAR(150) NOT NULL,
    descripcion   TEXT,
    tipo          VARCHAR(20)  NOT NULL CHECK (tipo IN ('DEPARTAMENTO', 'CABANA', 'CASA')),
    capacidad     INT          NOT NULL CHECK (capacidad > 0),
    dormitorios   INT          NOT NULL DEFAULT 1 CHECK (dormitorios >= 0),
    banos         INT          NOT NULL DEFAULT 1 CHECK (banos >= 0),
    precio_base   NUMERIC(10,0) NOT NULL CHECK (precio_base > 0),   -- precio por noche (CLP)
    direccion     VARCHAR(200),
    ubicacion     geometry(Point, 4326) NOT NULL,
    barrio_id     INT REFERENCES barrio(id),        -- lo completa un trigger
    estado        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO' CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    creado_en     TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Distancia de cada alojamiento al punto de interés más cercano de cada categoría.
-- La llena el procedimiento sp_calcular_distancias_poi.
CREATE TABLE distancia_poi (
    alojamiento_id    INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    categoria_id      INT NOT NULL REFERENCES categoria_poi(id),
    punto_interes_id  INT NOT NULL REFERENCES punto_interes(id) ON DELETE CASCADE,
    distancia_m       NUMERIC(10,1) NOT NULL,
    calculado_en      TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (alojamiento_id, categoria_id)
);

-- Tarifas por temporada (ej. verano). Si una fecha no cae en ninguna, se usa precio_base.
CREATE TABLE tarifa_temporada (
    id              SERIAL PRIMARY KEY,
    alojamiento_id  INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    nombre          VARCHAR(60) NOT NULL,
    fecha_inicio    DATE NOT NULL,
    fecha_fin       DATE NOT NULL,
    precio_noche    NUMERIC(10,0) NOT NULL CHECK (precio_noche > 0),
    CHECK (fecha_fin >= fecha_inicio)
);

-- Fechas bloqueadas por el anfitrión (mantención, uso personal, etc.).
CREATE TABLE bloqueo (
    id              SERIAL PRIMARY KEY,
    alojamiento_id  INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    fecha_inicio    DATE NOT NULL,
    fecha_fin       DATE NOT NULL,          -- día en que termina el bloqueo (no incluido)
    motivo          VARCHAR(150),
    CHECK (fecha_fin > fecha_inicio)
);

-- Reservas. fecha_inicio = check-in, fecha_fin = check-out (esa noche no se cobra).
CREATE TABLE reserva (
    id                  SERIAL PRIMARY KEY,
    alojamiento_id      INT NOT NULL REFERENCES alojamiento(id),
    huesped_id          INT NOT NULL REFERENCES usuario(id),
    fecha_inicio        DATE NOT NULL,
    fecha_fin           DATE NOT NULL,
    cantidad_huespedes  INT  NOT NULL CHECK (cantidad_huespedes > 0),
    monto_total         NUMERIC(12,0),      -- lo calcula un trigger
    estado              VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE'
                        CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'COMPLETADA')),
    creado_en           TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (fecha_fin > fecha_inicio)
);

CREATE TABLE pago (
    id          SERIAL PRIMARY KEY,
    reserva_id  INT NOT NULL REFERENCES reserva(id),
    monto       NUMERIC(12,0) NOT NULL CHECK (monto > 0),
    metodo      VARCHAR(30) NOT NULL CHECK (metodo IN ('TARJETA_CREDITO', 'TARJETA_DEBITO', 'TRANSFERENCIA')),
    estado      VARCHAR(20) NOT NULL DEFAULT 'APROBADO' CHECK (estado IN ('APROBADO', 'RECHAZADO', 'REEMBOLSADO')),
    fecha       TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE resena (
    id            SERIAL PRIMARY KEY,
    reserva_id    INT NOT NULL UNIQUE REFERENCES reserva(id),   -- una reseña por reserva
    calificacion  INT NOT NULL CHECK (calificacion BETWEEN 1 AND 5),
    comentario    TEXT,
    fecha         TIMESTAMP NOT NULL DEFAULT NOW()
);

-- ---------------------------------------------------------------------
-- 2. ÍNDICES
-- ---------------------------------------------------------------------
-- Índices GIST sobre las columnas espaciales (obligatorios según el enunciado).
-- Sirven para ST_Contains / ST_Intersects (contención) y para el operador <-> (vecino más cercano).
CREATE INDEX idx_barrio_geom            ON barrio           USING GIST (geom);
CREATE INDEX idx_zona_restringida_geom  ON zona_restringida USING GIST (geom);
CREATE INDEX idx_alojamiento_ubicacion  ON alojamiento      USING GIST (ubicacion);
CREATE INDEX idx_poi_ubicacion          ON punto_interes    USING GIST (ubicacion);

-- Índices GIST sobre la conversión a geography: los usan ST_DWithin y ST_Distance
-- cuando trabajamos en METROS (consultas de proximidad).
CREATE INDEX idx_alojamiento_ubicacion_geog ON alojamiento   USING GIST ((ubicacion::geography));
CREATE INDEX idx_poi_ubicacion_geog         ON punto_interes USING GIST ((ubicacion::geography));

-- Índices normales (B-tree) para las búsquedas más frecuentes.
CREATE INDEX idx_reserva_alojamiento_fechas ON reserva (alojamiento_id, fecha_inicio, fecha_fin);
CREATE INDEX idx_reserva_huesped            ON reserva (huesped_id);
CREATE INDEX idx_alojamiento_anfitrion      ON alojamiento (anfitrion_id);
CREATE INDEX idx_alojamiento_tipo_capacidad ON alojamiento (tipo, capacidad);

-- ---------------------------------------------------------------------
-- 3. FUNCIONES Y PROCEDIMIENTOS ALMACENADOS
-- ---------------------------------------------------------------------

-- Precio de UNA noche: si la fecha cae en una temporada se usa ese precio, si no el precio base.
CREATE OR REPLACE FUNCTION fn_precio_noche(p_alojamiento_id INT, p_fecha DATE)
RETURNS NUMERIC AS $$
DECLARE
    v_precio NUMERIC;
BEGIN
    SELECT t.precio_noche INTO v_precio
    FROM tarifa_temporada t
    WHERE t.alojamiento_id = p_alojamiento_id
      AND p_fecha BETWEEN t.fecha_inicio AND t.fecha_fin
    ORDER BY t.id DESC
    LIMIT 1;

    IF v_precio IS NULL THEN
        SELECT a.precio_base INTO v_precio FROM alojamiento a WHERE a.id = p_alojamiento_id;
    END IF;

    RETURN v_precio;
END;
$$ LANGUAGE plpgsql;

-- Monto total de una estadía: suma noche por noche (la noche del check-out no se cobra).
CREATE OR REPLACE FUNCTION fn_calcular_monto(p_alojamiento_id INT, p_inicio DATE, p_fin DATE)
RETURNS NUMERIC AS $$
DECLARE
    v_total NUMERIC := 0;
    v_dia   DATE    := p_inicio;
BEGIN
    WHILE v_dia < p_fin LOOP
        v_total := v_total + fn_precio_noche(p_alojamiento_id, v_dia);
        v_dia   := v_dia + 1;
    END LOOP;
    RETURN v_total;
END;
$$ LANGUAGE plpgsql;

-- PROCEDIMIENTO ALMACENADO (requisito del Grupo 4):
-- Calcula y guarda, para UN alojamiento, la distancia en metros al punto de interés
-- más cercano de CADA categoría (metro, playa, museo, ...).
--  * El operador <-> sobre geography usa el índice GIST para encontrar el más cercano.
--  * ST_Distance sobre geography entrega la distancia real en metros.
CREATE OR REPLACE PROCEDURE sp_calcular_distancias_poi(p_alojamiento_id INT)
LANGUAGE plpgsql AS $$
DECLARE
    v_ubicacion  geometry;
    v_categoria  RECORD;
    v_poi_id     INT;
    v_distancia  NUMERIC;
BEGIN
    SELECT ubicacion INTO v_ubicacion FROM alojamiento WHERE id = p_alojamiento_id;
    IF v_ubicacion IS NULL THEN
        RAISE EXCEPTION 'El alojamiento % no existe', p_alojamiento_id;
    END IF;

    -- Se borran los valores anteriores y se vuelven a calcular
    DELETE FROM distancia_poi WHERE alojamiento_id = p_alojamiento_id;

    FOR v_categoria IN SELECT id FROM categoria_poi LOOP
        SELECT p.id, ST_Distance(p.ubicacion::geography, v_ubicacion::geography)
          INTO v_poi_id, v_distancia
        FROM punto_interes p
        WHERE p.categoria_id = v_categoria.id
        ORDER BY p.ubicacion::geography <-> v_ubicacion::geography
        LIMIT 1;

        -- Si la categoría no tiene puntos de interés, no se inserta nada
        IF v_poi_id IS NOT NULL THEN
            INSERT INTO distancia_poi (alojamiento_id, categoria_id, punto_interes_id, distancia_m)
            VALUES (p_alojamiento_id, v_categoria.id, v_poi_id, ROUND(v_distancia, 1));
        END IF;
    END LOOP;
END;
$$;

-- Recalcula las distancias de TODOS los alojamientos (se usa al agregar/cambiar puntos de interés).
CREATE OR REPLACE PROCEDURE sp_calcular_distancias_todos()
LANGUAGE plpgsql AS $$
DECLARE
    v_alojamiento RECORD;
BEGIN
    FOR v_alojamiento IN SELECT id FROM alojamiento LOOP
        CALL sp_calcular_distancias_poi(v_alojamiento.id);
    END LOOP;
END;
$$;

-- PRECIO SUGERIDO POR UBICACIÓN (requisito del Grupo 4):
-- Promedio del precio por noche de los alojamientos ACTIVOS del mismo tipo y capacidad
-- que están a 1 km o menos (ST_DWithin en metros) del punto indicado.
-- p_excluir_id sirve para no comparar un alojamiento consigo mismo.
CREATE OR REPLACE FUNCTION fn_precio_sugerido(
    p_tipo       VARCHAR,
    p_capacidad  INT,
    p_lon        DOUBLE PRECISION,
    p_lat        DOUBLE PRECISION,
    p_excluir_id INT DEFAULT NULL
)
RETURNS TABLE (precio_sugerido NUMERIC, cantidad_similares BIGINT, precio_minimo NUMERIC, precio_maximo NUMERIC)
AS $$
    SELECT ROUND(AVG(a.precio_base), 0),
           COUNT(*),
           MIN(a.precio_base),
           MAX(a.precio_base)
    FROM alojamiento a
    WHERE a.estado = 'ACTIVO'
      AND a.tipo = p_tipo
      AND a.capacidad = p_capacidad
      AND (p_excluir_id IS NULL OR a.id <> p_excluir_id)
      AND ST_DWithin(a.ubicacion::geography,
                     ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography,
                     1000);
$$ LANGUAGE sql STABLE;

-- ---------------------------------------------------------------------
-- 4. TRIGGERS
-- ---------------------------------------------------------------------

-- 4.1 ZONIFICACIÓN MUNICIPAL (requisito del Grupo 4):
-- Impide publicar (insertar o mover / reactivar) un alojamiento ACTIVO cuya ubicación
-- esté dentro de un polígono donde se restringe el arriendo de corto plazo.
CREATE OR REPLACE FUNCTION fn_trg_zonificacion_municipal()
RETURNS TRIGGER AS $$
DECLARE
    v_zona VARCHAR;
BEGIN
    IF NEW.estado = 'ACTIVO' THEN
        SELECT z.nombre INTO v_zona
        FROM zona_restringida z
        WHERE ST_Contains(z.geom, NEW.ubicacion)
        LIMIT 1;

        IF v_zona IS NOT NULL THEN
            RAISE EXCEPTION 'No se puede publicar el alojamiento: la ubicación está dentro de la zona restringida "%" (normativa municipal de arriendo turístico de corto plazo)', v_zona;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_a_zonificacion_municipal
BEFORE INSERT OR UPDATE OF ubicacion, estado ON alojamiento
FOR EACH ROW EXECUTE FUNCTION fn_trg_zonificacion_municipal();

-- 4.2 Asigna automáticamente el barrio según el polígono que contiene la ubicación.
CREATE OR REPLACE FUNCTION fn_trg_asignar_barrio()
RETURNS TRIGGER AS $$
BEGIN
    SELECT b.id INTO NEW.barrio_id
    FROM barrio b
    WHERE ST_Contains(b.geom, NEW.ubicacion)
    LIMIT 1;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_b_asignar_barrio
BEFORE INSERT OR UPDATE OF ubicacion ON alojamiento
FOR EACH ROW EXECUTE FUNCTION fn_trg_asignar_barrio();

-- 4.3 Cuando se crea un alojamiento o cambia su ubicación, se recalculan sus distancias.
CREATE OR REPLACE FUNCTION fn_trg_distancias_alojamiento()
RETURNS TRIGGER AS $$
BEGIN
    CALL sp_calcular_distancias_poi(NEW.id);
    RETURN NULL;   -- en un trigger AFTER el valor de retorno no se usa
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_distancias_alojamiento
AFTER INSERT OR UPDATE OF ubicacion ON alojamiento
FOR EACH ROW EXECUTE FUNCTION fn_trg_distancias_alojamiento();

-- 4.4 Cuando cambian los puntos de interés, se recalculan las distancias de todos.
CREATE OR REPLACE FUNCTION fn_trg_distancias_poi()
RETURNS TRIGGER AS $$
BEGIN
    CALL sp_calcular_distancias_todos();
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_distancias_poi
AFTER INSERT OR UPDATE OR DELETE ON punto_interes
FOR EACH STATEMENT EXECUTE FUNCTION fn_trg_distancias_poi();

-- 4.5 Validación de reservas: disponibilidad, capacidad y cálculo del monto.
CREATE OR REPLACE FUNCTION fn_trg_validar_reserva()
RETURNS TRIGGER AS $$
DECLARE
    v_capacidad INT;
    v_estado    VARCHAR;
    v_choques   INT;
BEGIN
    SELECT capacidad, estado INTO v_capacidad, v_estado
    FROM alojamiento WHERE id = NEW.alojamiento_id;

    -- Solo se validan las reservas "vivas" (pendientes o confirmadas)
    IF NEW.estado IN ('PENDIENTE', 'CONFIRMADA') THEN

        IF TG_OP = 'INSERT' AND v_estado <> 'ACTIVO' THEN
            RAISE EXCEPTION 'El alojamiento no está disponible para reservas';
        END IF;

        IF TG_OP = 'INSERT' AND NEW.fecha_inicio < CURRENT_DATE THEN
            RAISE EXCEPTION 'No se puede reservar con fecha de inicio en el pasado';
        END IF;

        IF NEW.cantidad_huespedes > v_capacidad THEN
            RAISE EXCEPTION 'La cantidad de huéspedes (%) supera la capacidad del alojamiento (%)',
                NEW.cantidad_huespedes, v_capacidad;
        END IF;

        -- Dos rangos [a, b) y [c, d) se cruzan si a < d y c < b
        SELECT COUNT(*) INTO v_choques
        FROM reserva r
        WHERE r.alojamiento_id = NEW.alojamiento_id
          AND r.id <> COALESCE(NEW.id, -1)
          AND r.estado IN ('PENDIENTE', 'CONFIRMADA')
          AND r.fecha_inicio < NEW.fecha_fin
          AND NEW.fecha_inicio < r.fecha_fin;

        IF v_choques > 0 THEN
            RAISE EXCEPTION 'El alojamiento ya tiene una reserva en esas fechas';
        END IF;

        SELECT COUNT(*) INTO v_choques
        FROM bloqueo b
        WHERE b.alojamiento_id = NEW.alojamiento_id
          AND b.fecha_inicio < NEW.fecha_fin
          AND NEW.fecha_inicio < b.fecha_fin;

        IF v_choques > 0 THEN
            RAISE EXCEPTION 'El anfitrión bloqueó esas fechas';
        END IF;
    END IF;

    -- El monto se calcula siempre en la base de datos (el cliente no lo puede manipular)
    IF TG_OP = 'INSERT' OR NEW.fecha_inicio <> OLD.fecha_inicio OR NEW.fecha_fin <> OLD.fecha_fin THEN
        NEW.monto_total := fn_calcular_monto(NEW.alojamiento_id, NEW.fecha_inicio, NEW.fecha_fin);
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_validar_reserva
BEFORE INSERT OR UPDATE ON reserva
FOR EACH ROW EXECUTE FUNCTION fn_trg_validar_reserva();

-- 4.6 Solo se puede reseñar una estadía pagada que ya terminó.
CREATE OR REPLACE FUNCTION fn_trg_validar_resena()
RETURNS TRIGGER AS $$
DECLARE
    v_estado VARCHAR;
    v_fin    DATE;
BEGIN
    SELECT estado, fecha_fin INTO v_estado, v_fin FROM reserva WHERE id = NEW.reserva_id;

    IF v_estado NOT IN ('CONFIRMADA', 'COMPLETADA') THEN
        RAISE EXCEPTION 'Solo se pueden reseñar reservas pagadas';
    END IF;
    IF v_fin > CURRENT_DATE THEN
        RAISE EXCEPTION 'Solo se puede reseñar después del check-out (%)', v_fin;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_validar_resena
BEFORE INSERT ON resena
FOR EACH ROW EXECUTE FUNCTION fn_trg_validar_resena();

-- ---------------------------------------------------------------------
-- 5. DATOS DE PRUEBA (SEEDERS)
--    Zona: Viña del Mar y Valparaíso. Coordenadas aproximadas.
--    Contraseña de todos los usuarios: clave123
-- ---------------------------------------------------------------------

INSERT INTO usuario (nombre, email, password_hash, rol, telefono) VALUES
('Administrador',   'admin@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'ADMIN',     '+56911111111'),
('Carolina Rojas',  'carolina@alojamientos.cl', crypt('clave123', gen_salt('bf')), 'ANFITRION', '+56922222222'),
('Pedro Muñoz',     'pedro@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'ANFITRION', '+56933333333'),
('Ana Torres',      'ana@alojamientos.cl',      crypt('clave123', gen_salt('bf')), 'HUESPED',   '+56944444444'),
('Diego Soto',      'diego@alojamientos.cl',    crypt('clave123', gen_salt('bf')), 'HUESPED',   '+56955555555');

-- Barrios (polígonos aproximados). Formato WKT: POLYGON((lon lat, lon lat, ...)) cerrado.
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

-- Puntos de interés. ST_MakePoint(longitud, latitud)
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

-- Alojamientos (los triggers asignan el barrio y calculan las distancias a los POI).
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

-- IMPORTANTE: las fechas se calculan desde CURRENT_DATE (hoy) para que el script
-- funcione igual sin importar el día en que se ejecute. Ej: CURRENT_DATE + 7 = en una semana.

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

-- Reservas (pasadas = COMPLETADA, futuras = CONFIRMADA o PENDIENTE). El monto lo calcula el trigger.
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

-- ---------------------------------------------------------------------
-- 6. VISTA MATERIALIZADA (requisito del Grupo 4)
--    "Presión Turística por Barrio": por cada polígono de barrio y cada mes,
--    cantidad de alojamientos activos, noches reservadas y % de ocupación.
--    Se actualiza con: REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio;
-- ---------------------------------------------------------------------
CREATE MATERIALIZED VIEW mv_presion_turistica_barrio AS
WITH noches AS (
    -- Una fila por cada noche reservada (generate_series "expande" la reserva día a día).
    -- Así una reserva del 28-dic al 2-ene suma noches a diciembre Y a enero.
    SELECT r.alojamiento_id,
           date_trunc('month', dia)::date AS mes
    FROM reserva r,
         generate_series(r.fecha_inicio, r.fecha_fin - 1, INTERVAL '1 day') AS dia
    WHERE r.estado IN ('CONFIRMADA', 'COMPLETADA')
),
meses AS (
    SELECT DISTINCT mes FROM noches
),
resumen AS (
    SELECT b.id     AS barrio_id,
           b.nombre AS barrio,
           b.comuna,
           m.mes,
           EXTRACT(DAY FROM (m.mes + INTERVAL '1 month' - INTERVAL '1 day'))::int AS dias_mes,
           (SELECT COUNT(*)
              FROM alojamiento a
             WHERE a.estado = 'ACTIVO'
               AND ST_Contains(b.geom, a.ubicacion)) AS alojamientos_activos,
           (SELECT COUNT(*)
              FROM noches n
              JOIN alojamiento a ON a.id = n.alojamiento_id
             WHERE n.mes = m.mes
               AND ST_Contains(b.geom, a.ubicacion)) AS noches_reservadas,
           ROUND((ST_Area(b.geom::geography) / 1000000.0)::numeric, 2) AS area_km2,
           b.geom
    FROM barrio b
    CROSS JOIN meses m
)
SELECT barrio_id, barrio, comuna, mes, dias_mes,
       alojamientos_activos,
       noches_reservadas,
       -- ocupación = noches reservadas / noches disponibles del mes
       ROUND(100.0 * noches_reservadas / NULLIF(alojamientos_activos * dias_mes, 0), 2) AS ocupacion_pct,
       area_km2,
       ROUND(alojamientos_activos / NULLIF(area_km2, 0), 2) AS alojamientos_por_km2,
       geom
FROM resumen;

CREATE UNIQUE INDEX idx_mv_presion_barrio_mes ON mv_presion_turistica_barrio (barrio_id, mes);
CREATE INDEX idx_mv_presion_geom ON mv_presion_turistica_barrio USING GIST (geom);

-- =====================================================================
--  PRUEBAS RÁPIDAS (descomentar para probar en psql)
-- =====================================================================
-- 1) Trigger de zonificación: esta inserción debe FALLAR (está en la Zona Típica de Valparaíso)
-- INSERT INTO alojamiento (anfitrion_id, titulo, tipo, capacidad, precio_base, ubicacion)
-- VALUES (2, 'Prueba zona restringida', 'DEPARTAMENTO', 2, 40000, ST_SetSRID(ST_MakePoint(-71.6270, -33.0420), 4326));
--
-- 2) Distancias guardadas por el procedimiento:
-- SELECT a.titulo, c.nombre, p.nombre, d.distancia_m FROM distancia_poi d
--   JOIN alojamiento a ON a.id = d.alojamiento_id JOIN categoria_poi c ON c.id = d.categoria_id
--   JOIN punto_interes p ON p.id = d.punto_interes_id ORDER BY a.id, c.id;
--
-- 3) Precio sugerido para un depto de 4 personas en Viña Centro:
-- SELECT * FROM fn_precio_sugerido('DEPARTAMENTO', 4, -71.5510, -33.0240);
--
-- 4) Vista materializada:
-- SELECT barrio, mes, alojamientos_activos, noches_reservadas, ocupacion_pct FROM mv_presion_turistica_barrio ORDER BY mes, barrio;
