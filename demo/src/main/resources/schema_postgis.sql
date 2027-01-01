-- Crear tablas : Laboratorio 2

CREATE EXTENSION IF NOT EXISTS postgis^;



-- Ubicación GPS del alojamiento
ALTER TABLE alojamiento ADD COLUMN IF NOT EXISTS ubicacion geometry(Point, 4326)^;

-- Un alojamiento ACTIVO está publicado; INACTIVO no aparece en búsquedas
ALTER TABLE alojamiento ADD COLUMN IF NOT EXISTS estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO'^;


-- Polígonos de barrios / sectores de las comunas
CREATE TABLE IF NOT EXISTS barrio (
	id_barrio SERIAL PRIMARY KEY,
	nombre VARCHAR(100) NOT NULL,
	comuna VARCHAR(100) NOT NULL,
	geom geometry(Polygon, 4326) NOT NULL
)^;

-- Polígonos donde la normativa municipal restringe el arriendo turístico de corto plazo
CREATE TABLE IF NOT EXISTS zona_restringida (
	id_zona SERIAL PRIMARY KEY,
	nombre VARCHAR(150) NOT NULL,
	comuna VARCHAR(100) NOT NULL,
	normativa VARCHAR(255),
	geom geometry(Polygon, 4326) NOT NULL
)^;

-- Categorías de puntos de interés (METRO, PLAYA, MUSEO)
CREATE TABLE IF NOT EXISTS categoria_poi (
	id_categoria SERIAL PRIMARY KEY,
	nombre VARCHAR(50) NOT NULL UNIQUE
)^;

-- Puntos de interés turístico
CREATE TABLE IF NOT EXISTS punto_interes (
	id_punto SERIAL PRIMARY KEY,
	nombre VARCHAR(150) NOT NULL,
	id_categoria INT NOT NULL REFERENCES categoria_poi(id_categoria) ON DELETE CASCADE,
	ubicacion geometry(Point, 4326) NOT NULL
)^;

-- Distancia de cada alojamiento al punto de interés más cercano de cada categoría.
CREATE TABLE IF NOT EXISTS distancia_poi (
	id_alojamiento INT NOT NULL REFERENCES alojamiento(id_alojamiento) ON DELETE CASCADE,
	id_categoria INT NOT NULL REFERENCES categoria_poi(id_categoria) ON DELETE CASCADE,
	id_punto INT NOT NULL REFERENCES punto_interes(id_punto) ON DELETE CASCADE,
	distancia_m NUMERIC(10,1) NOT NULL,
	calculado_en TIMESTAMP NOT NULL DEFAULT NOW(),
	PRIMARY KEY (id_alojamiento, id_categoria)
)^;



-- Índices GIST 

-- Para contención y vecino más cercano 
CREATE INDEX IF NOT EXISTS idx_alojamiento_ubicacion ON alojamiento USING GIST (ubicacion)^;
CREATE INDEX IF NOT EXISTS idx_punto_interes_ubicacion ON punto_interes USING GIST (ubicacion)^;
CREATE INDEX IF NOT EXISTS idx_barrio_geom ON barrio USING GIST (geom)^;
CREATE INDEX IF NOT EXISTS idx_zona_restringida_geom ON zona_restringida USING GIST (geom)^;

-- Para distancias en METROS
CREATE INDEX IF NOT EXISTS idx_alojamiento_ubicacion_geog ON alojamiento USING GIST ((ubicacion::geography))^;
CREATE INDEX IF NOT EXISTS idx_punto_interes_ubicacion_geog ON punto_interes USING GIST ((ubicacion::geography))^;



-- Vista materializada "Presión Turística por Barrio"

CREATE MATERIALIZED VIEW IF NOT EXISTS mv_presion_turistica_barrio AS
WITH noches AS (
    -- Una fila por cada noche reservada 
    SELECT r.id_alojamiento,
           date_trunc('month', dia)::date AS mes
    FROM reserva r,
         generate_series(r.fecha_inicio, r.fecha_fin - 1, INTERVAL '1 day') AS dia
    WHERE r.estado_reserva IN ('CONFIRMADA', 'FINALIZADA')
),
meses AS (
    SELECT DISTINCT mes FROM noches
),
resumen AS (
    SELECT b.id_barrio,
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
              JOIN alojamiento a ON a.id_alojamiento = n.id_alojamiento
             WHERE n.mes = m.mes
               AND ST_Contains(b.geom, a.ubicacion)) AS noches_reservadas,
           b.geom
    FROM barrio b
    CROSS JOIN meses m
)
SELECT id_barrio, barrio, comuna, mes, dias_mes,
       alojamientos_activos,
       noches_reservadas,
       -- ocupación = noches reservadas / noches disponibles del mes
       COALESCE(ROUND(100.0 * noches_reservadas / NULLIF(alojamientos_activos * dias_mes, 0), 2), 0) AS ocupacion_pct,
       geom
FROM resumen
WITH NO DATA^;

CREATE UNIQUE INDEX IF NOT EXISTS idx_mv_presion_barrio_mes ON mv_presion_turistica_barrio (id_barrio, mes)^;
CREATE INDEX IF NOT EXISTS idx_mv_presion_geom ON mv_presion_turistica_barrio USING GIST (geom)^;
