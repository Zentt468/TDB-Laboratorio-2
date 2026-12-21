package cl.usach.tbd.alojamientos.entidades;

/**
 * Datos para crear una reserva. Tabla: reserva.
 * El monto_total no se recibe: lo calcula un trigger en la base de datos.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class ReservaEntity {

    private Integer id;
    private Integer alojamientoId;
    private String fechaInicio;
    private String fechaFin;
    private Integer cantidadHuespedes;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getAlojamientoId() {
        return alojamientoId;
    }

    public void setAlojamientoId(Integer alojamientoId) {
        this.alojamientoId = alojamientoId;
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

    public Integer getCantidadHuespedes() {
        return cantidadHuespedes;
    }

    public void setCantidadHuespedes(Integer cantidadHuespedes) {
        this.cantidadHuespedes = cantidadHuespedes;
    }
}
