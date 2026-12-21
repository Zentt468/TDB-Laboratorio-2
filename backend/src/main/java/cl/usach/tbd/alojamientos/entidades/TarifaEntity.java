package cl.usach.tbd.alojamientos.entidades;

/**
 * Tarifa de temporada de un alojamiento. Tabla: tarifa_temporada.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class TarifaEntity {

    private Integer id;
    private String nombre;
    private String fechaInicio;
    private String fechaFin;
    private Integer precioNoche;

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

    public String getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(String fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public String getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(String fechaFin) {
        this.fechaFin = fechaFin;
    }

    public Integer getPrecioNoche() {
        return precioNoche;
    }

    public void setPrecioNoche(Integer precioNoche) {
        this.precioNoche = precioNoche;
    }
}
