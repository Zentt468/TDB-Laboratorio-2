package cl.usach.tbd.alojamientos.entidades;

/**
 * Datos para pagar una reserva. Tabla: pago.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class PagoEntity {

    private Integer id;
    private String metodo;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getMetodo() {
        return metodo;
    }

    public void setMetodo(String metodo) {
        this.metodo = metodo;
    }
}
