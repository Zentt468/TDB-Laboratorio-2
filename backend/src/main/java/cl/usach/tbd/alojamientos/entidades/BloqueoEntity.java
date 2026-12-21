package cl.usach.tbd.alojamientos.entidades;

/**
 * Fechas bloqueadas por el anfitrión. Tabla: bloqueo.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class BloqueoEntity {

    private Integer id;
    private String fechaInicio;
    private String fechaFin;
    private String motivo;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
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

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
