package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import java.util.List;
import cl.usach.tbd.alojamientos.entidades.AlojamientoEntity;

import javax.sql.DataSource;
import java.util.Map;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Acceso a la tabla alojamiento y sus tablas relacionadas (tarifas, bloqueos, distancias, reseñas).
 */
@Repository
public class AlojamientoRepositorio {

    @Autowired
    private DataSource dataSource;

    // Columnas que se muestran en los listados. ST_AsGeoJSON transforma el punto en GeoJSON.
    private static final String COLUMNAS =
            "a.id, a.titulo, a.tipo, a.capacidad, a.dormitorios, a.banos, a.precio_base, "
            + "a.direccion, a.estado, a.anfitrion_id, b.nombre AS barrio, b.comuna, "
            + "ST_Y(a.ubicacion) AS lat, ST_X(a.ubicacion) AS lon, "
            + "ST_AsGeoJSON(a.ubicacion) AS geometria ";

    /**
     * TAREA POSTGIS DEL GRUPO 4: búsqueda por punto + radio + rango de fechas.
     *  - ST_DWithin(geography, geography, metros) filtra los alojamientos dentro del radio
     *    (usa el índice GIST sobre ubicacion::geography).
     *  - NOT EXISTS descarta los que tienen reservas o bloqueos que se cruzan con las fechas.
     *  - Se ordena por distancia (ST_Distance en metros).
     * Devuelve un GeoJSON FeatureCollection.
     */
    public Map<String, Object> buscarDisponibles(double lat, double lon, int radioMetros, Date inicio, Date fin,
                                        int huespedes, String tipo) throws SQLException {
        String sql =
                "WITH punto AS (SELECT ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography AS g) "
                + "SELECT " + COLUMNAS + ", "
                + "       ROUND(ST_Distance(a.ubicacion::geography, punto.g)::numeric, 0) AS distancia_m, "
                + "       fn_calcular_monto(a.id, ?, ?) AS monto_estadia, "
                + "       (SELECT ROUND(AVG(re.calificacion), 1) FROM resena re "
                + "          JOIN reserva r2 ON r2.id = re.reserva_id WHERE r2.alojamiento_id = a.id) AS calificacion "
                + "FROM alojamiento a "
                + "CROSS JOIN punto "
                + "LEFT JOIN barrio b ON b.id = a.barrio_id "
                + "WHERE a.estado = 'ACTIVO' "
                + "  AND a.capacidad >= ? "
                + "  AND (? IS NULL OR a.tipo = ?) "
                + "  AND ST_DWithin(a.ubicacion::geography, punto.g, ?) "
                + "  AND NOT EXISTS (SELECT 1 FROM reserva r "
                + "                  WHERE r.alojamiento_id = a.id "
                + "                    AND r.estado IN ('PENDIENTE', 'CONFIRMADA') "
                + "                    AND r.fecha_inicio < ? AND ? < r.fecha_fin) "
                + "  AND NOT EXISTS (SELECT 1 FROM bloqueo bl "
                + "                  WHERE bl.alojamiento_id = a.id "
                + "                    AND bl.fecha_inicio < ? AND ? < bl.fecha_fin) "
                + "ORDER BY distancia_m";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDouble(1, lon);          // ST_MakePoint recibe (longitud, latitud)
            ps.setDouble(2, lat);
            ps.setDate(3, inicio);
            ps.setDate(4, fin);
            ps.setInt(5, huespedes);
            ps.setString(6, tipo);
            ps.setString(7, tipo);
            ps.setInt(8, radioMetros);
            ps.setDate(9, fin);            // reserva.fecha_inicio < fin buscado
            ps.setDate(10, inicio);        // inicio buscado < reserva.fecha_fin
            ps.setDate(11, fin);
            ps.setDate(12, inicio);

            ResultSet rs = ps.executeQuery();
            return UtilJdbc.filasAGeoJson(rs);
        }
    }

    /** Todos los alojamientos activos (para el mapa general). */
    public Map<String, Object> listarActivos() throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM alojamiento a LEFT JOIN barrio b ON b.id = a.barrio_id "
                + "WHERE a.estado = 'ACTIVO' ORDER BY a.id";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return UtilJdbc.filasAGeoJson(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> listarPorAnfitrion(int anfitrionId) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM alojamiento a LEFT JOIN barrio b ON b.id = a.barrio_id "
                + "WHERE a.anfitrion_id = ? ORDER BY a.id";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, anfitrionId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    /** Datos principales de un alojamiento, o null si no existe. */
    public Map<String, Object> buscarPorId(int id) throws SQLException {
        String sql = "SELECT " + COLUMNAS + ", a.descripcion, u.nombre AS anfitrion, "
                + "  (SELECT ROUND(AVG(re.calificacion), 1) FROM resena re "
                + "     JOIN reserva r ON r.id = re.reserva_id WHERE r.alojamiento_id = a.id) AS calificacion "
                + "FROM alojamiento a "
                + "JOIN usuario u ON u.id = a.anfitrion_id "
                + "LEFT JOIN barrio b ON b.id = a.barrio_id "
                + "WHERE a.id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return UtilJdbc.filaAMapa(rs);
            }
            return null;
        }
    }

    /** Distancias guardadas por el procedimiento sp_calcular_distancias_poi (ficha del alojamiento). */
    public List<Map<String, Object>> distanciasPuntosInteres(int alojamientoId) throws SQLException {
        String sql = "SELECT c.nombre AS categoria, p.nombre AS punto_interes, d.distancia_m, d.calculado_en, "
                + "       ST_AsGeoJSON(p.ubicacion) AS geometria "
                + "FROM distancia_poi d "
                + "JOIN categoria_poi c ON c.id = d.categoria_id "
                + "JOIN punto_interes p ON p.id = d.punto_interes_id "
                + "WHERE d.alojamiento_id = ? ORDER BY d.distancia_m";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> tarifas(int alojamientoId) throws SQLException {
        String sql = "SELECT id, nombre, fecha_inicio, fecha_fin, precio_noche FROM tarifa_temporada "
                + "WHERE alojamiento_id = ? ORDER BY fecha_inicio";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> bloqueos(int alojamientoId) throws SQLException {
        String sql = "SELECT id, fecha_inicio, fecha_fin, motivo FROM bloqueo "
                + "WHERE alojamiento_id = ? ORDER BY fecha_inicio";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    /** Fechas ocupadas (reservas vivas) para mostrar en el calendario. Sin datos del huésped. */
    public List<Map<String, Object>> fechasOcupadas(int alojamientoId) throws SQLException {
        String sql = "SELECT fecha_inicio, fecha_fin FROM reserva "
                + "WHERE alojamiento_id = ? AND estado IN ('PENDIENTE', 'CONFIRMADA') AND fecha_fin >= CURRENT_DATE "
                + "ORDER BY fecha_inicio";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> resenas(int alojamientoId) throws SQLException {
        String sql = "SELECT re.id, re.calificacion, re.comentario, re.fecha, u.nombre AS huesped "
                + "FROM resena re "
                + "JOIN reserva r ON r.id = re.reserva_id "
                + "JOIN usuario u ON u.id = r.huesped_id "
                + "WHERE r.alojamiento_id = ? ORDER BY re.fecha DESC";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    /** Devuelve el id del anfitrión dueño, o -1 si el alojamiento no existe. */
    public int obtenerAnfitrionId(int alojamientoId) throws SQLException {
        String sql = "SELECT anfitrion_id FROM alojamiento WHERE id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return -1;
        }
    }

    /**
     * Inserta un alojamiento. Al insertar se ejecutan los triggers:
     *  - trg_a_zonificacion_municipal: rechaza la ubicación si está en una zona restringida.
     *  - trg_b_asignar_barrio: asigna el barrio con ST_Contains.
     *  - trg_distancias_alojamiento: llama al procedimiento que calcula las distancias a los POI.
     */
    public int crear(int anfitrionId, AlojamientoEntity datos) throws SQLException {
        String sql = "INSERT INTO alojamiento (anfitrion_id, titulo, descripcion, tipo, capacidad, dormitorios, "
                + "banos, precio_base, direccion, ubicacion) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)) RETURNING id";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, anfitrionId);
            ps.setString(2, datos.getTitulo());
            ps.setString(3, datos.getDescripcion());
            ps.setString(4, datos.getTipo());
            ps.setInt(5, datos.getCapacidad());
            ps.setInt(6, datos.getDormitorios());
            ps.setInt(7, datos.getBanos());
            ps.setInt(8, datos.getPrecioBase());
            ps.setString(9, datos.getDireccion());
            ps.setDouble(10, datos.getLon());
            ps.setDouble(11, datos.getLat());

            ResultSet rs = ps.executeQuery();
            rs.next();
            return rs.getInt("id");
        }
    }

    /** Actualiza todos los datos editables (los triggers vuelven a validar la ubicación). */
    public void actualizar(int id, AlojamientoEntity datos) throws SQLException {
        String sql = "UPDATE alojamiento SET titulo = ?, descripcion = ?, tipo = ?, capacidad = ?, dormitorios = ?, "
                + "banos = ?, precio_base = ?, direccion = ?, estado = ?, "
                + "ubicacion = ST_SetSRID(ST_MakePoint(?, ?), 4326) "
                + "WHERE id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, datos.getTitulo());
            ps.setString(2, datos.getDescripcion());
            ps.setString(3, datos.getTipo());
            ps.setInt(4, datos.getCapacidad());
            ps.setInt(5, datos.getDormitorios());
            ps.setInt(6, datos.getBanos());
            ps.setInt(7, datos.getPrecioBase());
            ps.setString(8, datos.getDireccion());
            ps.setString(9, datos.getEstado());
            ps.setDouble(10, datos.getLon());
            ps.setDouble(11, datos.getLat());
            ps.setInt(12, id);
            ps.executeUpdate();
        }
    }

    public void cambiarEstado(int id, String estado) throws SQLException {
        String sql = "UPDATE alojamiento SET estado = ? WHERE id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public Map<String, Object> agregarTarifa(int alojamientoId, String nombre, Date inicio, Date fin, int precio) throws SQLException {
        String sql = "INSERT INTO tarifa_temporada (alojamiento_id, nombre, fecha_inicio, fecha_fin, precio_noche) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id, nombre, fecha_inicio, fecha_fin, precio_noche";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            ps.setString(2, nombre);
            ps.setDate(3, inicio);
            ps.setDate(4, fin);
            ps.setInt(5, precio);
            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }

    public Map<String, Object> agregarBloqueo(int alojamientoId, Date inicio, Date fin, String motivo) throws SQLException {
        String sql = "INSERT INTO bloqueo (alojamiento_id, fecha_inicio, fecha_fin, motivo) "
                + "VALUES (?, ?, ?, ?) RETURNING id, fecha_inicio, fecha_fin, motivo";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            ps.setDate(2, inicio);
            ps.setDate(3, fin);
            ps.setString(4, motivo);
            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }

    /** Ejecuta el procedimiento almacenado para un alojamiento (CALL). */
    public void recalcularDistancias(int alojamientoId) throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("CALL sp_calcular_distancias_poi(?)")) {
            ps.setInt(1, alojamientoId);
            ps.execute();
        }
    }

    /**
     * PRECIO SUGERIDO: llama a la función fn_precio_sugerido, que promedia el precio de los
     * alojamientos del mismo tipo y capacidad a 1 km o menos (ST_DWithin).
     */
    public Map<String, Object> precioSugerido(String tipo, int capacidad, double lat, double lon, int excluirId) throws SQLException {
        String sql = "SELECT * FROM fn_precio_sugerido(?, ?, ?, ?, ?)";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, tipo);
            ps.setInt(2, capacidad);
            ps.setDouble(3, lon);
            ps.setDouble(4, lat);
            if (excluirId > 0) {
                ps.setInt(5, excluirId);
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }
}
