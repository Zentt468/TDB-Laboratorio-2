package cl.usach.tbd.alojamientos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Punto de entrada de la API.
 *
 * Arquitectura por capas:
 *   Controlador (rutas HTTP) -> Servicio (validaciones y permisos) -> Repositorio (SQL con JDBC) -> PostgreSQL
 *
 * Se excluye UserDetailsServiceAutoConfiguration porque los usuarios se validan con nuestro propio JWT.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AlojamientosApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlojamientosApplication.class, args);
    }
}
