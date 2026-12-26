package cl.usach.tbd.alojamientos.seguridad;


public class UsuarioToken {

    private final int id;
    private final String email;
    private final String nombre;
    private final String rol;

    public UsuarioToken(int id, String email, String nombre, String rol) {
        this.id = id;
        this.email = email;
        this.nombre = nombre;
        this.rol = rol;
    }

    public int getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNombre() {
        return nombre;
    }

    public String getRol() {
        return rol;
    }

    public boolean esAdmin() {
        return rol.equals("ADMIN");
    }
}
