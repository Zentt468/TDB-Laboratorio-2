package cl.usach.tbd.alojamientos.entidades;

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
