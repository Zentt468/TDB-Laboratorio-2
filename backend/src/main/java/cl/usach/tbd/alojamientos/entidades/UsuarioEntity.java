package cl.usach.tbd.alojamientos.entidades;

/**
 * Datos de un usuario (registro e inicio de sesión). Tabla: usuario.
 * En el JSON los nombres van con guion bajo (ej. precioBase -> "precio_base").
 */
public class UsuarioEntity {

    private Integer id;
    private String nombre;
    private String email;
    private String password;
    private String rol;
    private String telefono;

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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }
}
