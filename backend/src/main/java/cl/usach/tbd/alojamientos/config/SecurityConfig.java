package cl.usach.tbd.alojamientos.config;

import cl.usach.tbd.alojamientos.seguridad.JwtFiltro;
import cl.usach.tbd.alojamientos.seguridad.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuración de seguridad.
 *  - @EnableMethodSecurity activa las anotaciones @PreAuthorize de los controladores (RBAC).
 *  - Sin sesiones (STATELESS): cada petición se identifica solo con su token JWT.
 *  - JwtFiltro (middleware) se ejecuta antes de cada controlador.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private JwtUtil jwtUtil;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        // Spring Security 6 se configura con esta sintaxis (x -> x.algo()), es la forma oficial
        http.csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Todas las rutas "pasan"; quién puede usar cada una lo decide @PreAuthorize en el controlador
            .authorizeHttpRequests(rutas -> rutas.anyRequest().permitAll())
            .addFilterBefore(new JwtFiltro(jwtUtil), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** CORS: permite que el frontend (otro puerto) llame a la API desde el navegador. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuracion = new CorsConfiguration();

        List<String> origenes = new ArrayList<>();
        origenes.add("*");
        configuracion.setAllowedOriginPatterns(origenes);

        List<String> metodos = new ArrayList<>();
        metodos.add("GET");
        metodos.add("POST");
        metodos.add("PUT");
        metodos.add("DELETE");
        metodos.add("OPTIONS");
        configuracion.setAllowedMethods(metodos);

        List<String> cabeceras = new ArrayList<>();
        cabeceras.add("Content-Type");
        cabeceras.add("Authorization");
        configuracion.setAllowedHeaders(cabeceras);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }
}
