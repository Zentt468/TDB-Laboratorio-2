--  Laboratorio 2 - Taller de Base de Datos 2-2026
--  Grupo 4: Plataforma de Arriendo de Alojamientos Turísticos


CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;   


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

-- 1. TABLAS

-- Usuarios del sistema
CREATE TABLE usuario (
    id             SERIAL PRIMARY KEY,
    nombre         VARCHAR(100) NOT NULL,
    email          VARCHAR(120) NOT NULL UNIQUE,
    password_hash  TEXT         NOT NULL,
    rol            VARCHAR(20)  NOT NULL CHECK (rol IN ('ADMIN', 'ANFITRION', 'HUESPED')),
    telefono       VARCHAR(20),
    creado_en      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Polígonos de barrios / sectores de las comunas
CREATE TABLE barrio (
    id      SERIAL PRIMARY KEY,
    nombre  VARCHAR(100) NOT NULL,
    comuna  VARCHAR(100) NOT NULL,
    geom    geometry(Polygon, 4326) NOT NULL
);

-- Polígonos donde la normativa municipal restringe el arriendo turístico de corto plazo
CREATE TABLE zona_restringida (
    id           SERIAL PRIMARY KEY,
    nombre       VARCHAR(150) NOT NULL,
    comuna       VARCHAR(100) NOT NULL,
    normativa    VARCHAR(255),
    geom         geometry(Polygon, 4326) NOT NULL
);

-- Categorías de puntos de interés
CREATE TABLE categoria_poi (
    id      SERIAL PRIMARY KEY,
    nombre  VARCHAR(50) NOT NULL UNIQUE
);

-- Puntos de interés turístico
CREATE TABLE punto_interes (
    id            SERIAL PRIMARY KEY,
    nombre        VARCHAR(150) NOT NULL,
    categoria_id  INT NOT NULL REFERENCES categoria_poi(id),
    ubicacion     geometry(Point, 4326) NOT NULL
);

-- Alojamientos publicados por los anfitriones
CREATE TABLE alojamiento (
    id            SERIAL PRIMARY KEY,
    anfitrion_id  INT NOT NULL REFERENCES usuario(id),
    titulo        VARCHAR(150) NOT NULL,
    descripcion   TEXT,
    tipo          VARCHAR(20)  NOT NULL CHECK (tipo IN ('DEPARTAMENTO', 'CABANA', 'CASA')),
    capacidad     INT          NOT NULL CHECK (capacidad > 0),
    dormitorios   INT          NOT NULL DEFAULT 1 CHECK (dormitorios >= 0),
    banos         INT          NOT NULL DEFAULT 1 CHECK (banos >= 0),
    precio_base   NUMERIC(10,0) NOT NULL CHECK (precio_base > 0),   
    direccion     VARCHAR(200),
    ubicacion     geometry(Point, 4326) NOT NULL,
    barrio_id     INT REFERENCES barrio(id),        -- lo completa un trigger
    estado        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO' CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    creado_en     TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Distancia de cada alojamiento al punto de interés más cercano de cada categoría
CREATE TABLE distancia_poi (
    alojamiento_id    INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    categoria_id      INT NOT NULL REFERENCES categoria_poi(id),
    punto_interes_id  INT NOT NULL REFERENCES punto_interes(id) ON DELETE CASCADE,
    distancia_m       NUMERIC(10,1) NOT NULL,
    calculado_en      TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (alojamiento_id, categoria_id)
);

-- Tarifas por temporada, si una fecha no cae en ninguna se usa el precio_base
CREATE TABLE tarifa_temporada (
    id              SERIAL PRIMARY KEY,
    alojamiento_id  INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    nombre          VARCHAR(60) NOT NULL,
    fecha_inicio    DATE NOT NULL,
    fecha_fin       DATE NOT NULL,
    precio_noche    NUMERIC(10,0) NOT NULL CHECK (precio_noche > 0),
    CHECK (fecha_fin >= fecha_inicio)
);

-- Fechas bloqueadas por el anfitrión 
CREATE TABLE bloqueo (
    id              SERIAL PRIMARY KEY,
    alojamiento_id  INT NOT NULL REFERENCES alojamiento(id) ON DELETE CASCADE,
    fecha_inicio    DATE NOT NULL,
    fecha_fin       DATE NOT NULL,          
    motivo          VARCHAR(150),
    CHECK (fecha_fin > fecha_inicio)
);

-- Reservas
CREATE TABLE reserva (
    id                  SERIAL PRIMARY KEY,
    alojamiento_id      INT NOT NULL REFERENCES alojamiento(id),
    huesped_id          INT NOT NULL REFERENCES usuario(id),
    fecha_inicio        DATE NOT NULL,
    fecha_fin           DATE NOT NULL,
    cantidad_huespedes  INT  NOT NULL CHECK (cantidad_huespedes > 0),
    monto_total         NUMERIC(12,0),     
    estado              VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE'
                        CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'COMPLETADA')),
    creado_en           TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (fecha_fin > fecha_inicio)
);

-- Pago
CREATE TABLE pago (
    id          SERIAL PRIMARY KEY,
    reserva_id  INT NOT NULL REFERENCES reserva(id),
    monto       NUMERIC(12,0) NOT NULL CHECK (monto > 0),
    metodo      VARCHAR(30) NOT NULL CHECK (metodo IN ('TARJETA_CREDITO', 'TARJETA_DEBITO', 'TRANSFERENCIA')),
    estado      VARCHAR(20) NOT NULL DEFAULT 'APROBADO' CHECK (estado IN ('APROBADO', 'RECHAZADO', 'REEMBOLSADO')),
    fecha       TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Reseña
CREATE TABLE resena (
    id            SERIAL PRIMARY KEY,
    reserva_id    INT NOT NULL UNIQUE REFERENCES reserva(id),   -- una reseña por reserva
    calificacion  INT NOT NULL CHECK (calificacion BETWEEN 1 AND 5),
    comentario    TEXT,
    fecha         TIMESTAMP NOT NULL DEFAULT NOW()
);


-- 2. ÍNDICES

-- Índices GIST

CREATE INDEX idx_barrio_geom            ON barrio           USING GIST (geom);
CREATE INDEX idx_zona_restringida_geom  ON zona_restringida USING GIST (geom);
CREATE INDEX idx_alojamiento_ubicacion  ON alojamiento      USING GIST (ubicacion);
CREATE INDEX idx_poi_ubicacion          ON punto_interes    USING GIST (ubicacion);

-- Índices GIST sobre geography
CREATE INDEX idx_alojamiento_ubicacion_geog ON alojamiento   USING GIST ((ubicacion::geography));
CREATE INDEX idx_poi_ubicacion_geog         ON punto_interes USING GIST ((ubicacion::geography));

-- Índices normales para las búsquedas más frecuentes
CREATE INDEX idx_reserva_alojamiento_fechas ON reserva (alojamiento_id, fecha_inicio, fecha_fin);
CREATE INDEX idx_reserva_huesped            ON reserva (huesped_id);
CREATE INDEX idx_alojamiento_anfitrion      ON alojamiento (anfitrion_id);
CREATE INDEX idx_alojamiento_tipo_capacidad ON alojamiento (tipo, capacidad);


-- 3. FUNCIONES Y PROCEDIMIENTOS ALMACENADOS

-- Precio de una noche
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

-- Monto total de una estadía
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

-- Procedimineto almacenado 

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

-- Recalcula las distancias de todos los alojamientos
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

-- Funcion que calcula el precio sugerido por noche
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


-- 4. TRIGGERS

-- Trigger 1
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

-- Trigger 2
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

-- Trigger 3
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

-- Trigger 4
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

-- Trigger 5
CREATE OR REPLACE FUNCTION fn_trg_validar_reserva()
RETURNS TRIGGER AS $$
DECLARE
    v_capacidad INT;
    v_estado    VARCHAR;
    v_choques   INT;
BEGIN
    SELECT capacidad, estado INTO v_capacidad, v_estado
    FROM alojamiento WHERE id = NEW.alojamiento_id;

    -- Solo se validan las reservas vivas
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

    -- El monto se calcula siempre en la base de datos 
    IF TG_OP = 'INSERT' OR NEW.fecha_inicio <> OLD.fecha_inicio OR NEW.fecha_fin <> OLD.fecha_fin THEN
        NEW.monto_total := fn_calcular_monto(NEW.alojamiento_id, NEW.fecha_inicio, NEW.fecha_fin);
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_validar_reserva
BEFORE INSERT OR UPDATE ON reserva
FOR EACH ROW EXECUTE FUNCTION fn_trg_validar_reserva();

-- Trigger 6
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

-- 5. VISTA MATERIALIZADA 

CREATE MATERIALIZED VIEW mv_presion_turistica_barrio AS
WITH noches AS (
    -- Una fila por cada noche reservada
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
FROM resumen
WITH NO DATA;

CREATE UNIQUE INDEX idx_mv_presion_barrio_mes ON mv_presion_turistica_barrio (barrio_id, mes);
CREATE INDEX idx_mv_presion_geom ON mv_presion_turistica_barrio USING GIST (geom);
