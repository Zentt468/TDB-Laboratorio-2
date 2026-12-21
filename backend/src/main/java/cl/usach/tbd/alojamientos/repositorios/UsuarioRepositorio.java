package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import java.util.Map;
import javax.sql.DataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Acceso a la tabla usuario.
 * Las contraseñas se encriptan con bcrypt dentro de PostgreSQL (extensión pgcrypto):
 *   crypt('clave', gen_salt('bf'))  -> guarda el hash
 *   password_hash = crypt('clave', password_hash)  -> compara al iniciar sesión
 *
 * Nota: "try (...)" cierra automáticamente la conexión y la consulta al terminar.
 */
@Repository
public class UsuarioRepositorio {

    @Autowired
    private DataSource dataSource;

    public Map<String, Object> crear(String nombre, String email, String password, String rol, String telefono) throws SQLException {
        String sql = "INSERT INTO usuario (nombre, email, password_hash, rol, telefono) "
                + "VALUES (?, ?, crypt(?, gen_salt('bf')), ?, ?) "
                + "RETURNING id, nombre, email, rol, telefono";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombre);
            ps.setString(2, email);
            ps.setString(3, password);
            ps.setString(4, rol);
            ps.setString(5, telefono);

            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }

    /** Devuelve el usuario si el email y la contraseña son correctos, o null si no. */
    public Map<String, Object> verificarCredenciales(String email, String password) throws SQLException {
        String sql = "SELECT id, nombre, email, rol, telefono FROM usuario "
                + "WHERE email = ? AND password_hash = crypt(?, password_hash)";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, password);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return UtilJdbc.filaAMapa(rs);
            }
            return null;
        }
    }

    public Map<String, Object> buscarPorId(int id) throws SQLException {
        String sql = "SELECT id, nombre, email, rol, telefono, creado_en FROM usuario WHERE id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return UtilJdbc.filaAMapa(rs);
            }
            return null;
        }
    }
}
