package cl.usach.tbd.alojamientos.errores;

import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Errores que ocurren ANTES de entrar al método del controlador, por lo que su try/catch no los ve:
 *  - @PreAuthorize rechazó la petición (401 sin sesión / 403 sin permiso)
 *  - el JSON del cuerpo está mal escrito, falta un parámetro o tiene un tipo incorrecto
 *  - la ruta no existe
 * Los errores de cada endpoint (validaciones, triggers, etc.) se manejan en el propio controlador.
 */
@RestControllerAdvice
public class ManejadorErrores {

    /** @PreAuthorize rechazó la petición: 401 si no inició sesión, 403 si su rol no tiene permiso. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<?> sinPermiso(AccessDeniedException e) {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof UsuarioToken)) {
            return respuesta(401, "Debe iniciar sesión para usar esta ruta");
        }
        UsuarioToken usuario = (UsuarioToken) autenticacion.getPrincipal();
        return respuesta(403, "No tiene permisos para esta acción (rol: " + usuario.getRol() + ")");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> jsonInvalido(HttpMessageNotReadableException e) {
        return respuesta(400, "El cuerpo de la petición no es un JSON válido o tiene tipos incorrectos");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<?> faltaParametro(MissingServletRequestParameterException e) {
        return respuesta(400, "El parámetro '" + e.getParameterName() + "' es obligatorio");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<?> tipoIncorrecto(MethodArgumentTypeMismatchException e) {
        return respuesta(400, "El valor de '" + e.getName() + "' no tiene el formato correcto");
    }

    // Cualquier otro error (ruta inexistente, método no permitido, error inesperado)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> otroError(Exception e) {
        if (e instanceof ErrorResponse) {
            int estado = ((ErrorResponse) e).getStatusCode().value();
            if (estado == 404) {
                return respuesta(404, "Ruta no encontrada");
            }
            return respuesta(estado, e.getMessage());
        }
        e.printStackTrace();
        return respuesta(500, "Error interno del servidor");
    }

    private ResponseEntity<?> respuesta(int estado, String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("estado", estado);
        cuerpo.put("error", mensaje);
        return ResponseEntity.status(estado).body(cuerpo);
    }
}
