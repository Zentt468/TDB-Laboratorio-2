package cl.usach.tbd.alojamientos.util;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public class UtilJdbc {

    private static final ObjectMapper JSON = new ObjectMapper();

   
    public static Map<String, Object> filaAMapa(ResultSet rs) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        Map<String, Object> fila = new LinkedHashMap<>();

        for (int i = 1; i <= md.getColumnCount(); i++) {
            String columna = md.getColumnLabel(i);
            Object valor = rs.getObject(i);

            if (valor == null) {
                fila.put(columna, null);
            } else if (columna.equals("geometria")) {
                fila.put(columna, leerGeoJson(rs.getString(i)));
            } else if (valor instanceof Number || valor instanceof Boolean || valor instanceof String) {
                fila.put(columna, valor);
            } else {
                fila.put(columna, valor.toString());
            }
        }
        return fila;
    }

    
    public static List<Map<String, Object>> filasALista(ResultSet rs) throws SQLException {
        List<Map<String, Object>> lista = new ArrayList<>();
        while (rs.next()) {
            lista.add(filaAMapa(rs));
        }
        return lista;
    }

    
    public static Map<String, Object> filasAGeoJson(ResultSet rs) throws SQLException {
        List<Map<String, Object>> features = new ArrayList<>();

        while (rs.next()) {
            Map<String, Object> propiedades = filaAMapa(rs);
            Object geometria = propiedades.remove("geometria");

            Map<String, Object> feature = new LinkedHashMap<>();
            feature.put("type", "Feature");
            feature.put("geometry", geometria);
            feature.put("properties", propiedades);
            features.add(feature);
        }

        Map<String, Object> coleccion = new LinkedHashMap<>();
        coleccion.put("type", "FeatureCollection");
        coleccion.put("total", features.size());
        coleccion.put("features", features);
        return coleccion;
    }

    
    public static int entero(Map<String, Object> fila, String clave) {
        return ((Number) fila.get(clave)).intValue();
    }

    public static double decimal(Map<String, Object> fila, String clave) {
        return ((Number) fila.get(clave)).doubleValue();
    }

  
    public static String mensajeError(SQLException e) {
        String codigo = e.getSQLState();
        if ("23505".equals(codigo)) {
            return "Ya existe un registro con esos datos";
        }
        if ("23503".equals(codigo)) {
            return "Se hace referencia a un registro que no existe";
        }
        if (codigo != null && codigo.startsWith("08")) {
            return "No se pudo conectar con la base de datos";
        }

        String mensaje = e.getMessage();
        if (mensaje == null) {
            return "Error de base de datos";
        }
        int salto = mensaje.indexOf('\n');
        if (salto >= 0) {
            mensaje = mensaje.substring(0, salto);
        }
        if (mensaje.startsWith("ERROR: ")) {
            mensaje = mensaje.substring(7);
        }
        return mensaje.trim();
    }

    private static Object leerGeoJson(String texto) throws SQLException {
        try {
            return JSON.readValue(texto, Map.class);
        } catch (Exception e) {
            throw new SQLException("GeoJSON inválido: " + texto);
        }
    }
}
