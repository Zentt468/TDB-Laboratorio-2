package cl.usach.tbd.alojamientos.entidades;

import java.util.Map;


public class ZonaRestringidaEntity {

    private Integer id;
    private String nombre;
    private String comuna;
    private String normativa;
    private Map<String, Object> geometria;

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

    public String getComuna() {
        return comuna;
    }

    public void setComuna(String comuna) {
        this.comuna = comuna;
    }

    public String getNormativa() {
        return normativa;
    }

    public void setNormativa(String normativa) {
        this.normativa = normativa;
    }

    public Map<String, Object> getGeometria() {
        return geometria;
    }

    public void setGeometria(Map<String, Object> geometria) {
        this.geometria = geometria;
    }
}
