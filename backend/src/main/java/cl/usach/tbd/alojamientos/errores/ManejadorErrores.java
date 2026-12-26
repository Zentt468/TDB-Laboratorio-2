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


@RestControllerAdvice
public class ManejadorErrores {

    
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
