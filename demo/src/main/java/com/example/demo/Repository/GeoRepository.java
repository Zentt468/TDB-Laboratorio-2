package com.example.demo.Repository;

import com.example.demo.DTO.AlojamientoUbicacionDTO;
import com.example.demo.DTO.DistanciaPoiDTO;
import com.example.demo.DTO.PrecioSugeridoDTO;
import com.example.demo.Repository.RowMapper.DistanciaPoiRowMapper;
import com.example.demo.Repository.RowMapper.PrecioSugeridoRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// Consultas espaciales (PostGIS) del Laboratorio 2.
// Las respuestas geográficas se arman como GeoJSON directamente en PostgreSQL
// (json_build_object + ST_AsGeoJSON) y se devuelven como texto.
@Repository
public class GeoRepository {

    private final JdbcClient jdbcClient;
    private final DistanciaPoiRowMapper distanciaPoiRowMapper = new DistanciaPoiRowMapper();
    private final PrecioSugeridoRowMapper precioSugeridoRowMapper = new PrecioSugeridoRowMapper();

    //Constructor de la clase para las inyecciones de dependencias
    public GeoRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    // Propiedades de un alojamiento que se envían en el GeoJSON (mismos nombres que AlojamientoEntity)
    private static final String PROPIEDADES_ALOJAMIENTO = """
            'id_alojamiento', a.id_alojamiento,
            'id_usuario', a.id_usuario,
            'titulo', a.titulo,
            'tipo_alojamiento', a.tipo_alojamiento,
            'ciudad', a.ciudad,
            'direccion', a.direccion,
            'capacidad', a.capacidad,
            'estadia_min', a.estadia_min,
            'precio_noche', a.precio_noche,
            'politica_cancel', a.politica_cancel,
            'imagenUrl', a.imagen_url,
            'estado', a.estado,
            'lat', ST_Y(a.ubicacion),
            'lon', ST_X(a.ubicacion),
            'barrio', (SELECT b.nombre FROM barrio b WHERE ST_Contains(b.geom, a.ubicacion) LIMIT 1)
            """;

    //Obtener todos los alojamientos activos con ubicación, como GeoJSON (para el mapa)
    public String findAlojamientosGeoJson() {
        String sql = """
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(a.ubicacion)::json,
                        'properties', json_build_object(""" + PROPIEDADES_ALOJAMIENTO + """
                        )
                    ) ORDER BY a.id_alojamiento), '[]'::json)
                )::text
                FROM alojamiento a
                WHERE a.estado = 'ACTIVO' AND a.ubicacion IS NOT NULL
                """;
        return jdbcClient.sql(sql)
                .query(String.class)
                .single();
    }

    // TAREA POSTGIS DEL GRUPO 4: búsqueda por punto + radio + rango de fechas.
    //  - ST_DWithin(geography, geography, metros) filtra los alojamientos dentro del radio
    //    (usa el índice GIST sobre ubicacion::geography).
    //  - Se descartan los que tienen reservas que se cruzan con las fechas (operador && de daterange,
    //    igual que la búsqueda por ciudad del Laboratorio 1).
    //  - Se ordena por distancia (ST_Distance en metros). Devuelve un GeoJSON FeatureCollection.
    public String findCercanosDisponibles(Double lat, Double lon, Integer radio,
                                          java.time.LocalDate fechaInicio, java.time.LocalDate fechaFin,
                                          Integer huespedes, String tipo) {
        String sql = """
                WITH punto AS (
                    SELECT ST_SetSRID(ST_MakePoint(CAST(:lon AS double precision), CAST(:lat AS double precision)), 4326)::geography AS g
                ),
                resultados AS (
                    SELECT a.*,
                           ROUND(ST_Distance(a.ubicacion::geography, punto.g)::numeric, 0) AS distancia_m
                    FROM alojamiento a
                    CROSS JOIN punto
                    WHERE a.estado = 'ACTIVO'
                      AND a.ubicacion IS NOT NULL
                      AND a.capacidad >= :huespedes
                      AND (CAST(:tipo AS VARCHAR) IS NULL OR a.tipo_alojamiento = CAST(:tipo AS VARCHAR))
                      AND ST_DWithin(a.ubicacion::geography, punto.g, :radio)
                      AND a.id_alojamiento NOT IN (
                          SELECT r.id_alojamiento FROM reserva r
                          WHERE r.estado_reserva IN ('CONFIRMADA', 'FINALIZADA')
                          AND daterange(r.fecha_inicio, r.fecha_fin) && daterange(CAST(:fechaInicio AS date), CAST(:fechaFin AS date))
                      )
                )
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'total', COUNT(*),
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(a.ubicacion)::json,
                        'properties', json_build_object(""" + PROPIEDADES_ALOJAMIENTO + """
                            , 'distancia_m', a.distancia_m
                        )
                    ) ORDER BY a.distancia_m), '[]'::json)
                )::text
                FROM resultados a
                """;
        return jdbcClient.sql(sql)
                .param("lat", lat)
                .param("lon", lon)
                .param("radio", radio)
                .param("fechaInicio", fechaInicio)
                .param("fechaFin", fechaFin)
                .param("huespedes", huespedes)
                .param("tipo", tipo)
                .query(String.class)
                .single();
    }

    //Obtener las distancias a los puntos de interés de un alojamiento (las guarda el procedimiento)
    public List<DistanciaPoiDTO> findDistanciasByAlojamiento(Integer idAlojamiento) {
        String sql = """
                SELECT c.nombre AS categoria, p.nombre AS punto_interes, d.distancia_m
                FROM distancia_poi d
                JOIN categoria_poi c ON c.id_categoria = d.id_categoria
                JOIN punto_interes p ON p.id_punto = d.id_punto
                WHERE d.id_alojamiento = :idAlojamiento
                ORDER BY d.distancia_m
                """;
        return jdbcClient.sql(sql)
                .param("idAlojamiento", idAlojamiento)
                .query(distanciaPoiRowMapper)
                .list();
    }

    //Ejecutar el procedimiento almacenado para un alojamiento
    public void calcularDistancias(Integer idAlojamiento) {
        jdbcClient.sql("CALL sp_calcular_distancias_poi(:idAlojamiento)")
                .param("idAlojamiento", idAlojamiento)
                .update();
    }

    //Ejecutar el procedimiento almacenado para todos los alojamientos
    public void calcularDistanciasTodos() {
        jdbcClient.sql("CALL sp_calcular_distancias_todos()")
                .update();
    }

    //Precio sugerido: llama a la función fn_precio_sugerido (promedio de similares a 1 km)
    public Optional<PrecioSugeridoDTO> findPrecioSugerido(String tipo, Integer capacidad, Double lat, Double lon, Integer excluirId) {
        String sql = """
                SELECT * FROM fn_precio_sugerido(
                    CAST(:tipo AS VARCHAR),
                    CAST(:capacidad AS INT),
                    CAST(:lon AS double precision),
                    CAST(:lat AS double precision),
                    CAST(:excluirId AS INT))
                """;
        return jdbcClient.sql(sql)
                .param("tipo", tipo)
                .param("capacidad", capacidad)
                .param("lon", lon)
                .param("lat", lat)
                .param("excluirId", excluirId)
                .query(precioSugeridoRowMapper)
                .optional();
    }

    //Guardar un alojamiento con ubicación. Al insertar se ejecutan los triggers:
    //  trg_zonificacion_municipal (puede rechazarlo) y trg_distancias_alojamiento.
    public Integer saveConUbicacion(AlojamientoUbicacionDTO alojamiento) {
        String sql = """
                INSERT INTO alojamiento (id_usuario, titulo, tipo_alojamiento, direccion, capacidad, estadia_min, precio_noche, politica_cancel, ciudad, imagen_url, ubicacion)
                VALUES (:idUsuario, :titulo, :tipoAlojamiento, :direccion, :capacidad, :estadiaMin, :precioNoche, :politicaCancel, :ciudad, :imagenUrl,
                        ST_SetSRID(ST_MakePoint(CAST(:lon AS double precision), CAST(:lat AS double precision)), 4326))
                RETURNING id_alojamiento
                """;
        return jdbcClient.sql(sql)
                .param("idUsuario", alojamiento.getId_usuario())
                .param("titulo", alojamiento.getTitulo())
                .param("tipoAlojamiento", alojamiento.getTipo_alojamiento())
                .param("direccion", alojamiento.getDireccion())
                .param("capacidad", alojamiento.getCapacidad())
                .param("estadiaMin", alojamiento.getEstadia_min())
                .param("precioNoche", alojamiento.getPrecio_noche())
                .param("politicaCancel", alojamiento.getPolitica_cancel())
                .param("ciudad", alojamiento.getCiudad())
                .param("imagenUrl", alojamiento.getImagenUrl())
                .param("lon", alojamiento.getLon())
                .param("lat", alojamiento.getLat())
                .query(Integer.class)
                .single();
    }

    //Cambiar la ubicación de un alojamiento (los triggers vuelven a validar y recalcular)
    public void updateUbicacion(Integer idAlojamiento, Double lat, Double lon) {
        String sql = """
                UPDATE alojamiento
                SET ubicacion = ST_SetSRID(ST_MakePoint(CAST(:lon AS double precision), CAST(:lat AS double precision)), 4326)
                WHERE id_alojamiento = :idAlojamiento
                """;
        jdbcClient.sql(sql)
                .param("lon", lon)
                .param("lat", lat)
                .param("idAlojamiento", idAlojamiento)
                .update();
    }

    //Obtener los puntos de interés como GeoJSON (opcionalmente de una categoría)
    public String findPuntosInteresGeoJson(String categoria) {
        String sql = """
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(p.ubicacion)::json,
                        'properties', json_build_object('id_punto', p.id_punto, 'nombre', p.nombre, 'categoria', c.nombre)
                    ) ORDER BY c.nombre, p.nombre), '[]'::json)
                )::text
                FROM punto_interes p
                JOIN categoria_poi c ON c.id_categoria = p.id_categoria
                WHERE CAST(:categoria AS VARCHAR) IS NULL OR c.nombre = CAST(:categoria AS VARCHAR)
                """;
        return jdbcClient.sql(sql)
                .param("categoria", categoria)
                .query(String.class)
                .single();
    }

    //Crear un punto de interés (el trigger trg_distancias_poi recalcula todas las distancias)
    public Integer savePuntoInteres(String nombre, String categoria, Double lat, Double lon) {
        String sql = """
                INSERT INTO punto_interes (nombre, id_categoria, ubicacion)
                SELECT :nombre, c.id_categoria,
                       ST_SetSRID(ST_MakePoint(CAST(:lon AS double precision), CAST(:lat AS double precision)), 4326)
                FROM categoria_poi c
                WHERE c.nombre = :categoria
                RETURNING id_punto
                """;
        return jdbcClient.sql(sql)
                .param("nombre", nombre)
                .param("lon", lon)
                .param("lat", lat)
                .param("categoria", categoria)
                .query(Integer.class)
                .optional()
                .orElse(null);
    }

    //Obtener los polígonos de barrios como GeoJSON
    public String findBarriosGeoJson() {
        String sql = """
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(b.geom)::json,
                        'properties', json_build_object('id_barrio', b.id_barrio, 'nombre', b.nombre, 'comuna', b.comuna)
                    ) ORDER BY b.comuna, b.nombre), '[]'::json)
                )::text
                FROM barrio b
                """;
        return jdbcClient.sql(sql)
                .query(String.class)
                .single();
    }

    //Obtener las zonas restringidas como GeoJSON
    public String findZonasRestringidasGeoJson() {
        String sql = """
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(z.geom)::json,
                        'properties', json_build_object('id_zona', z.id_zona, 'nombre', z.nombre,
                                                        'comuna', z.comuna, 'normativa', z.normativa)
                    ) ORDER BY z.id_zona), '[]'::json)
                )::text
                FROM zona_restringida z
                """;
        return jdbcClient.sql(sql)
                .query(String.class)
                .single();
    }

    //Crear una zona restringida a partir de un GeoJSON Feature (PostGIS procesa el GeoJSON):
    // {"type":"Feature","geometry":{"type":"Polygon","coordinates":[...]},
    //  "properties":{"nombre":"...","comuna":"...","normativa":"..."}}
    public Integer saveZonaRestringida(String featureGeoJson) {
        String sql = """
                INSERT INTO zona_restringida (nombre, comuna, normativa, geom)
                SELECT f.feature -> 'properties' ->> 'nombre',
                       f.feature -> 'properties' ->> 'comuna',
                       f.feature -> 'properties' ->> 'normativa',
                       ST_SetSRID(ST_GeomFromGeoJSON(f.feature ->> 'geometry'), 4326)
                FROM (SELECT CAST(:feature AS json) AS feature) f
                RETURNING id_zona
                """;
        return jdbcClient.sql(sql)
                .param("feature", featureGeoJson)
                .query(Integer.class)
                .single();
    }

    //Obtener la vista materializada de presión turística para un mes, como GeoJSON
    public String findPresionTuristicaGeoJson(java.time.LocalDate mes) {
        String sql = """
                SELECT json_build_object(
                    'type', 'FeatureCollection',
                    'features', COALESCE(json_agg(json_build_object(
                        'type', 'Feature',
                        'geometry', ST_AsGeoJSON(v.geom)::json,
                        'properties', json_build_object(
                            'id_barrio', v.id_barrio,
                            'barrio', v.barrio,
                            'comuna', v.comuna,
                            'mes', to_char(v.mes, 'YYYY-MM'),
                            'dias_mes', v.dias_mes,
                            'alojamientos_activos', v.alojamientos_activos,
                            'noches_reservadas', v.noches_reservadas,
                            'ocupacion_pct', v.ocupacion_pct)
                    ) ORDER BY v.ocupacion_pct DESC), '[]'::json)
                )::text
                FROM mv_presion_turistica_barrio v
                WHERE v.mes = CAST(:mes AS date)
                """;
        return jdbcClient.sql(sql)
                .param("mes", mes)
                .query(String.class)
                .single();
    }

    //Meses disponibles en la vista materializada (formato AAAA-MM)
    public List<String> findMesesPresionTuristica() {
        String sql = """
                SELECT DISTINCT to_char(mes, 'YYYY-MM') AS mes
                FROM mv_presion_turistica_barrio
                ORDER BY mes
                """;
        return jdbcClient.sql(sql)
                .query(String.class)
                .list();
    }

    //Refrescar la vista materializada de presión turística
    public void refrescarPresionTuristica() {
        jdbcClient.sql("REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio")
                .update();
    }
}
