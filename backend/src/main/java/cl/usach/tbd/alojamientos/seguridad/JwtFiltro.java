package cl.usach.tbd.alojamientos.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * MIDDLEWARE DE AUTENTICACIÓN. Se ejecuta una vez antes de cada petición:
 *  - Si trae "Authorization: Bearer <token>" válido, registra al usuario en Spring Security
 *    con el permiso "ROLE_<rol>" (ej. ROLE_ANFITRION). Eso es lo que revisa @PreAuthorize.
 *  - Si el token es inválido o expiró, responde 401 de inmediato.
 *  - Si no trae token, sigue como anónimo (las rutas públicas funcionan, las protegidas darán 401).
 */
public class JwtFiltro extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    public JwtFiltro(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String cabecera = request.getHeader("Authorization");

        if (cabecera != null && cabecera.startsWith("Bearer ")) {
            String token = cabecera.substring(7).trim();
            UsuarioToken usuario = jwtUtil.validarToken(token);

            if (usuario == null) {
                response.setStatus(401);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"estado\":401,\"error\":\"Token inválido o expirado. Inicie sesión nuevamente\"}");
                return;
            }

            List<SimpleGrantedAuthority> permisos = new ArrayList<>();
            permisos.add(new SimpleGrantedAuthority("ROLE_" + usuario.getRol()));

            UsernamePasswordAuthenticationToken autenticacion =
                    new UsernamePasswordAuthenticationToken(usuario, null, permisos);
            SecurityContextHolder.getContext().setAuthentication(autenticacion);
        }

        chain.doFilter(request, response);
    }
}
