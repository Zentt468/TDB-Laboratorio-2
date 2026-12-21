package cl.usach.tbd.alojamientos.servicios;

import cl.usach.tbd.alojamientos.entidades.UsuarioEntity;
import cl.usach.tbd.alojamientos.repositorios.UsuarioRepositorio;
import cl.usach.tbd.alojamientos.seguridad.JwtUtil;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import cl.usach.tbd.alojamientos.util.Validar;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registro e inicio de sesión.
 */
@Service
public class AuthServicio {

    @Autowired
    private UsuarioRepositorio usuarioRepositorio;

    @Autowired
    private JwtUtil jwtUtil;

    public Map<String, Object> registrar(UsuarioEntity usuario) throws SQLException {
        String nombre = Validar.texto(usuario.getNombre(), "nombre");
        String email = Validar.texto(usuario.getEmail(), "email").toLowerCase();
        String password = Validar.texto(usuario.getPassword(), "password");
        String rol = Validar.texto(usuario.getRol(), "rol").toUpperCase();
        String telefono = Validar.textoOpcional(usuario.getTelefono());

        if (!email.contains("@")) {
            throw new IllegalArgumentException("El email no es válido");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 6 caracteres");
        }
        // Nadie puede registrarse como ADMIN desde la API pública
        Validar.opcion(rol, "rol", new String[]{"HUESPED", "ANFITRION"});

        Map<String, Object> creado = usuarioRepositorio.crear(nombre, email, password, rol, telefono);
        return respuestaConToken(creado);
    }

    /** Devuelve vacío si el email o la contraseña son incorrectos. */
    public Optional<Map<String, Object>> login(UsuarioEntity usuario) throws SQLException {
        String email = Validar.texto(usuario.getEmail(), "email").toLowerCase();
        String password = Validar.texto(usuario.getPassword(), "password");

        Map<String, Object> encontrado = usuarioRepositorio.verificarCredenciales(email, password);
        if (encontrado == null) {
            return Optional.empty();
        }
        return Optional.of(respuestaConToken(encontrado));
    }

    public Optional<Map<String, Object>> perfil(int id) throws SQLException {
        Map<String, Object> usuario = usuarioRepositorio.buscarPorId(id);
        if (usuario == null) {
            return Optional.empty();
        }
        return Optional.of(usuario);
    }

    private Map<String, Object> respuestaConToken(Map<String, Object> usuario) {
        String token = jwtUtil.crearToken(
                UtilJdbc.entero(usuario, "id"),
                (String) usuario.get("email"),
                (String) usuario.get("nombre"),
                (String) usuario.get("rol"));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("token", token);
        respuesta.put("usuario", usuario);
        return respuesta;
    }
}
