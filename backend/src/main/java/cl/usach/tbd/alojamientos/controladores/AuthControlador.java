package cl.usach.tbd.alojamientos.controladores;

import cl.usach.tbd.alojamientos.entidades.UsuarioEntity;
import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import cl.usach.tbd.alojamientos.servicios.AuthServicio;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    @Autowired
    private AuthServicio authServicio;

    // Registrar un usuario nuevo (HUESPED o ANFITRION)
    @PostMapping("/registro")
    public ResponseEntity<?> registrar(@RequestBody UsuarioEntity usuario) {
        try {
            Map<String, Object> respuesta = authServicio.registrar(usuario);
            return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Iniciar sesión y obtener un token JWT
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody UsuarioEntity usuario) {
        try {
            Optional<Map<String, Object>> respuesta = authServicio.login(usuario);
            if (respuesta.isPresent()) {
                return ResponseEntity.ok(respuesta.get());
            } else {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Email o contraseña incorrectos");
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener los datos del usuario con sesión iniciada
    @GetMapping("/perfil")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> perfil(@AuthenticationPrincipal UsuarioToken usuario) {
        try {
            Optional<Map<String, Object>> datos = authServicio.perfil(usuario.getId());
            if (datos.isPresent()) {
                return ResponseEntity.ok(datos.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuario no encontrado");
            }
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }
}
