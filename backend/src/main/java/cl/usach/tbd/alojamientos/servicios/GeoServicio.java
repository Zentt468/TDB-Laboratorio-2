package cl.usach.tbd.alojamientos.servicios;

import cl.usach.tbd.alojamientos.entidades.PuntoInteresEntity;
import cl.usach.tbd.alojamientos.entidades.ZonaRestringidaEntity;
import cl.usach.tbd.alojamientos.repositorios.GeoRepositorio;
import cl.usach.tbd.alojamientos.util.Validar;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Datos geográficos de apoyo (puntos de interés, barrios, zonas) y el mapa de presión turística.
 */
@Service
public class GeoServicio {

    @Autowired
    private GeoRepositorio geoRepositorio;

    private final ObjectMapper json = new ObjectMapper();

    public List<Map<String, Object>> categorias() throws SQLException {
        return geoRepositorio.categorias();
    }

    public Map<String, Object> puntosInteres(String categoria) throws SQLException {
        categoria = Validar.textoOpcional(categoria);
        if (categoria != null) {
            categoria = categoria.toUpperCase();
        }
        return geoRepositorio.puntosInteres(categoria);
    }

    /** El trigger trg_distancias_poi recalcula las distancias de todos los alojamientos. */
    public Map<String, Object> crearPuntoInteres(PuntoInteresEntity punto) throws SQLException {
        String nombre = Validar.texto(punto.getNombre(), "nombre");
        String categoria = Validar.texto(punto.getCategoria(), "categoria").toUpperCase();
        double lat = Validar.decimal(punto.getLat(), "lat");
        double lon = Validar.decimal(punto.getLon(), "lon");
        Validar.coordenadas(lat, lon);

        Map<String, Object> creado = geoRepositorio.crearPuntoInteres(nombre, categoria, lat, lon);
        if (creado == null) {
            throw new IllegalArgumentException("La categoría '" + categoria + "' no existe");
        }
        return creado;
    }

    public Map<String, Object> barrios() throws SQLException {
        return geoRepositorio.barrios();
    }

    public Map<String, Object> zonasRestringidas() throws SQLException {
        return geoRepositorio.zonasRestringidas();
    }

    public Map<String, Object> crearZonaRestringida(ZonaRestringidaEntity zona) throws SQLException {
        String nombre = Validar.texto(zona.getNombre(), "nombre");
        String comuna = Validar.texto(zona.getComuna(), "comuna");
        String normativa = Validar.textoOpcional(zona.getNormativa());

        Map<String, Object> geometria = zona.getGeometria();
        if (geometria == null || !"Polygon".equals(geometria.get("type"))) {
            throw new IllegalArgumentException("El campo 'geometria' debe ser un GeoJSON de tipo Polygon");
        }

        String geojson;
        try {
            geojson = json.writeValueAsString(geometria);   // Map -> texto GeoJSON para ST_GeomFromGeoJSON
        } catch (Exception e) {
            throw new IllegalArgumentException("Geometría inválida");
        }
        return geoRepositorio.crearZonaRestringida(nombre, comuna, normativa, geojson);
    }

    /** mes = "2026-12"  ->  se busca el mes 2026-12-01 en la vista materializada. */
    public Map<String, Object> presionTuristica(String mes) throws SQLException {
        mes = Validar.texto(mes, "mes");
        Date primerDia = Validar.fecha(mes + "-01", "mes");
        Map<String, Object> resultado = geoRepositorio.presionTuristica(primerDia);
        resultado.put("mes", mes);
        return resultado;
    }

    public List<Map<String, Object>> mesesPresionTuristica() throws SQLException {
        return geoRepositorio.mesesPresionTuristica();
    }
}
