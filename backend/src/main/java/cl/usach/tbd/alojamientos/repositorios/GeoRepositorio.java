package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Consultas de datos geográficos: puntos de interés, barrios, zonas restringidas
 * y la vista materializada de presión turística. Todo se entrega en GeoJSON.
 */
@Repository
public class GeoRepositorio {

    @Autowired
    private DataSource dataSource;

    public List<Map<String, Object>> categorias() throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT id, nombre FROM categoria_poi ORDER BY nombre")) {
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public Map<String, Object> puntosInteres(String categoria) throws SQLException {
        String sql = "SELECT p.id, p.nombre, c.nombre AS categoria, ST_AsGeoJSON(p.ubicacion) AS geometria "
                + "FROM punto_interes p JOIN categoria_poi c ON c.id = p.categoria_id "
                + "WHERE (? IS NULL OR c.nombre = ?) ORDER BY c.nombre, p.nombre";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, categoria);
            ps.setString(2, categoria);
            return UtilJdbc.filasAGeoJson(ps.executeQuery());
        }
    }

    /**
     * Inserta un punto de interés. El trigger trg_distancias_poi recalcula
     * automáticamente las distancias de todos los alojamientos.
     */
    public Map<String, Object> crearPuntoInteres(String nombre, String categoria, double lat, double lon) throws SQLException {
        String sql = "INSERT INTO punto_interes (nombre, categoria_id, ubicacion) "
                + "SELECT ?, c.id, ST_SetSRID(ST_MakePoint(?, ?), 4326) FROM categoria_poi c WHERE c.nombre = ? "
                + "RETURNING id, nombre, ST_AsGeoJSON(ubicacion) AS geometria";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombre);
            ps.setDouble(2, lon);
            ps.setDouble(3, lat);
            ps.setString(4, categoria);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return UtilJdbc.filaAMapa(rs);
            }
            return null;   // la categoría no existe
        }
    }

    public Map<String, Object> barrios() throws SQLException {
        String sql = "SELECT b.id, b.nombre, b.comuna, "
                + "  (SELECT COUNT(*) FROM alojamiento a WHERE a.barrio_id = b.id AND a.estado = 'ACTIVO') AS alojamientos_activos, "
                + "  ST_AsGeoJSON(b.geom) AS geometria "
                + "FROM barrio b ORDER BY b.comuna, b.nombre";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return UtilJdbc.filasAGeoJson(ps.executeQuery());
        }
    }

    public Map<String, Object> zonasRestringidas() throws SQLException {
        String sql = "SELECT id, nombre, comuna, normativa, ST_AsGeoJSON(geom) AS geometria "
                + "FROM zona_restringida ORDER BY id";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return UtilJdbc.filasAGeoJson(ps.executeQuery());
        }
    }

    /** Recibe la geometría en texto GeoJSON ({"type":"Polygon","coordinates":[...]}). */
    public Map<String, Object> crearZonaRestringida(String nombre, String comuna, String normativa, String geojson) throws SQLException {
        String sql = "INSERT INTO zona_restringida (nombre, comuna, normativa, geom) "
                + "VALUES (?, ?, ?, ST_SetSRID(ST_GeomFromGeoJSON(?), 4326)) "
                + "RETURNING id, nombre, comuna, normativa, ST_AsGeoJSON(geom) AS geometria";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombre);
            ps.setString(2, comuna);
            ps.setString(3, normativa);
            ps.setString(4, geojson);
            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }

    /** Lee la vista materializada para un mes (primer día del mes). */
    public Map<String, Object> presionTuristica(Date mes) throws SQLException {
        String sql = "SELECT barrio_id, barrio, comuna, mes, dias_mes, alojamientos_activos, noches_reservadas, "
                + "       COALESCE(ocupacion_pct, 0) AS ocupacion_pct, area_km2, alojamientos_por_km2, "
                + "       ST_AsGeoJSON(geom) AS geometria "
                + "FROM mv_presion_turistica_barrio WHERE mes = ? ORDER BY ocupacion_pct DESC NULLS LAST";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDate(1, mes);
            return UtilJdbc.filasAGeoJson(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> mesesPresionTuristica() throws SQLException {
        String sql = "SELECT DISTINCT to_char(mes, 'YYYY-MM') AS mes FROM mv_presion_turistica_barrio ORDER BY mes";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }
}
