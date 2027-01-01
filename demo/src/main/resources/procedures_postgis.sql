-- Procedimiento almacenado y Triggers : Laboratorio 2



-- Procedimiento Almacenado 3
CREATE OR REPLACE PROCEDURE sp_calcular_distancias_poi(p_id_alojamiento INT)
LANGUAGE plpgsql
AS $$
DECLARE
	v_ubicacion geometry;
	v_categoria RECORD;
	v_id_punto INT;
	v_distancia NUMERIC;
BEGIN
	SELECT ubicacion INTO v_ubicacion
	FROM alojamiento
	WHERE id_alojamiento = p_id_alojamiento;

	-- Se borran los valores anteriores y se vuelven a calcular
	DELETE FROM distancia_poi WHERE id_alojamiento = p_id_alojamiento;

	-- Si el alojamiento no tiene ubicación no hay nada que calcular
	IF v_ubicacion IS NULL THEN
		RETURN;
	END IF;

	FOR v_categoria IN SELECT id_categoria FROM categoria_poi LOOP
		SELECT p.id_punto, ST_Distance(p.ubicacion::geography, v_ubicacion::geography)
		INTO v_id_punto, v_distancia
		FROM punto_interes p
		WHERE p.id_categoria = v_categoria.id_categoria
		ORDER BY p.ubicacion::geography <-> v_ubicacion::geography
		LIMIT 1;

		-- Si la categoría no tiene puntos de interés, no se inserta nada
		IF v_id_punto IS NOT NULL THEN
			INSERT INTO distancia_poi (id_alojamiento, id_categoria, id_punto, distancia_m)
			VALUES (p_id_alojamiento, v_categoria.id_categoria, v_id_punto, ROUND(v_distancia, 1));
		END IF;
	END LOOP;
END;
$$^;


-- Recalcula las distancias de TODOS los alojamientos 
CREATE OR REPLACE PROCEDURE sp_calcular_distancias_todos()
LANGUAGE plpgsql
AS $$
DECLARE
	v_alojamiento RECORD;
BEGIN
	FOR v_alojamiento IN SELECT id_alojamiento FROM alojamiento LOOP
		CALL sp_calcular_distancias_poi(v_alojamiento.id_alojamiento);
	END LOOP;
END;
$$^;



-- Función: precio sugerido por ubicación 
CREATE OR REPLACE FUNCTION fn_precio_sugerido(
	p_tipo VARCHAR,
	p_capacidad INT,
	p_lon DOUBLE PRECISION,
	p_lat DOUBLE PRECISION,
	p_excluir_id INT DEFAULT NULL
)
RETURNS TABLE (precio_sugerido NUMERIC, cantidad_similares BIGINT, precio_minimo NUMERIC, precio_maximo NUMERIC)
AS $$
	SELECT ROUND(AVG(a.precio_noche), 0),
	       COUNT(*),
	       MIN(a.precio_noche),
	       MAX(a.precio_noche)
	FROM alojamiento a
	WHERE a.estado = 'ACTIVO'
	  AND a.tipo_alojamiento = p_tipo
	  AND a.capacidad = p_capacidad
	  AND (p_excluir_id IS NULL OR a.id_alojamiento <> p_excluir_id)
	  AND ST_DWithin(a.ubicacion::geography,
	                 ST_SetSRID(ST_MakePoint(p_lon, p_lat), 4326)::geography,
	                 1000);
$$ LANGUAGE sql STABLE^;



-- Trigger 3: Zonificación municipal 
CREATE OR REPLACE FUNCTION fn_zonificacion_municipal()
RETURNS TRIGGER AS $$
DECLARE
	v_zona VARCHAR;
BEGIN
	IF NEW.estado = 'ACTIVO' AND NEW.ubicacion IS NOT NULL THEN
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
$$ LANGUAGE plpgsql^;

CREATE OR REPLACE TRIGGER trg_zonificacion_municipal
BEFORE INSERT OR UPDATE OF ubicacion, estado ON alojamiento
FOR EACH ROW
EXECUTE FUNCTION fn_zonificacion_municipal()^;



-- Trigger 4: cuando se crea un alojamiento o cambia su ubicación, se llama al procedimiento.
CREATE OR REPLACE FUNCTION fn_distancias_alojamiento()
RETURNS TRIGGER AS $$
BEGIN
	CALL sp_calcular_distancias_poi(NEW.id_alojamiento);
	RETURN NULL;
END;
$$ LANGUAGE plpgsql^;

CREATE OR REPLACE TRIGGER trg_distancias_alojamiento
AFTER INSERT OR UPDATE OF ubicacion ON alojamiento
FOR EACH ROW
EXECUTE FUNCTION fn_distancias_alojamiento()^;


-- Trigger 5: cuando cambian los puntos de interés, se recalculan las distancias.
CREATE OR REPLACE FUNCTION fn_distancias_poi()
RETURNS TRIGGER AS $$
BEGIN
	CALL sp_calcular_distancias_todos();
	RETURN NULL;
END;
$$ LANGUAGE plpgsql^;

CREATE OR REPLACE TRIGGER trg_distancias_poi
AFTER INSERT OR UPDATE OR DELETE ON punto_interes
FOR EACH STATEMENT
EXECUTE FUNCTION fn_distancias_poi()^;
