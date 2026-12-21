package cl.usach.tbd.alojamientos.entidades;

/**
 * Punto de interés turístico (metro, playa, museo). Tabla: punto_interes.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class PuntoInteresEntity {

    private Integer id;
    private String nombre;
    private String categoria;
    private Double lat;
    private Double lon;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public Double getLat() {
        return lat;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public Double getLon() {
        return lon;
    }

    public void setLon(Double lon) {
        this.lon = lon;
    }
}
