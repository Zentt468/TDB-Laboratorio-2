package cl.usach.tbd.alojamientos.entidades;

/**
 * Reseña de una estadía. Tabla: resena.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class ResenaEntity {

    private Integer id;
    private Integer calificacion;
    private String comentario;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getCalificacion() {
        return calificacion;
    }

    public void setCalificacion(Integer calificacion) {
        this.calificacion = calificacion;
    }

    public String getComentario() {
        return comentario;
    }

    public void setComentario(String comentario) {
        this.comentario = comentario;
    }
}
