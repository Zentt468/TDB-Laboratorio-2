package cl.usach.tbd.alojamientos.controladores;

import cl.usach.tbd.alojamientos.entidades.AlojamientoEntity;
import cl.usach.tbd.alojamientos.entidades.BloqueoEntity;
import cl.usach.tbd.alojamientos.entidades.TarifaEntity;
import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import cl.usach.tbd.alojamientos.servicios.AlojamientoServicio;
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
@RequestMapping("/api/alojamientos")
public class AlojamientoControlador {

    @Autowired
    private AlojamientoServicio alojamientoServicio;

    // Obtener todos los alojamientos activos (GeoJSON) - pública
    @GetMapping
    public ResponseEntity<?> getAlojamientos() {
        try {
            Map<String, Object> geojson = alojamientoServicio.listarActivos();
            return ResponseEntity.ok(geojson);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Buscar por punto del mapa + radio + fechas, ordenado por distancia (ST_DWithin) - pública
    @GetMapping("/buscar")
    public ResponseEntity<?> buscarAlojamientos(@RequestParam Double lat,
                                                @RequestParam Double lon,
                                                @RequestParam(defaultValue = "2000") Integer radio,
                                                @RequestParam String inicio,
                                                @RequestParam String fin,
                                                @RequestParam(defaultValue = "1") Integer huespedes,
                                                @RequestParam(required = false) String tipo) {
        try {
            Map<String, Object> geojson = alojamientoServicio.buscar(lat, lon, radio, inicio, fin, huespedes, tipo);
            return ResponseEntity.ok(geojson);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Precio sugerido por noche según alojamientos similares a 1 km o menos
    @GetMapping("/precio-sugerido")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> getPrecioSugerido(@RequestParam(name = "alojamiento_id", required = false) Integer alojamientoId,
                                               @RequestParam(required = false) String tipo,
                                               @RequestParam(required = false) Integer capacidad,
                                               @RequestParam(required = false) Double lat,
                                               @RequestParam(required = false) Double lon) {
        try {
            Map<String, Object> sugerencia = alojamientoServicio.precioSugerido(alojamientoId, tipo, capacidad, lat, lon);
            return ResponseEntity.ok(sugerencia);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener los alojamientos del anfitrión con sesión iniciada
    @GetMapping("/mios")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> getMisAlojamientos(@AuthenticationPrincipal UsuarioToken usuario) {
        try {
            List<Map<String, Object>> lista = alojamientoServicio.misAlojamientos(usuario);
            return ResponseEntity.ok(lista);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener un alojamiento por su id (incluye distancias a puntos de interés) - pública
    @GetMapping("/{id}")
    public ResponseEntity<?> getAlojamientoById(@PathVariable Integer id) {
        try {
            Optional<Map<String, Object>> alojamiento = alojamientoServicio.buscarPorId(id);
            if (alojamiento.isPresent()) {
                return ResponseEntity.ok(alojamiento.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Alojamiento no encontrado");
            }
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Crear (publicar) un alojamiento. El trigger de zonificación puede rechazarlo
    @PostMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> createAlojamiento(@AuthenticationPrincipal UsuarioToken usuario,
                                               @RequestBody AlojamientoEntity alojamiento) {
        try {
            Map<String, Object> nuevo = alojamientoServicio.crear(usuario, alojamiento);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            // Aquí llega el mensaje del trigger de zonificación municipal
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Actualizar un alojamiento (dueño o admin)
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> updateAlojamiento(@AuthenticationPrincipal UsuarioToken usuario,
                                               @PathVariable Integer id,
                                               @RequestBody AlojamientoEntity alojamiento) {
        try {
            Map<String, Object> actualizado = alojamientoServicio.actualizar(usuario, id, alojamiento);
            return ResponseEntity.ok(actualizado);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Desactivar un alojamiento (dueño o admin)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> deleteAlojamiento(@AuthenticationPrincipal UsuarioToken usuario,
                                               @PathVariable Integer id) {
        try {
            alojamientoServicio.desactivar(usuario, id);
            return ResponseEntity.ok("Alojamiento desactivado");
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener las reseñas de un alojamiento - pública
    @GetMapping("/{id}/resenas")
    public ResponseEntity<?> getResenas(@PathVariable Integer id) {
        try {
            List<Map<String, Object>> resenas = alojamientoServicio.resenas(id);
            return ResponseEntity.ok(resenas);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Agregar una tarifa de temporada
    @PostMapping("/{id}/tarifas")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> createTarifa(@AuthenticationPrincipal UsuarioToken usuario,
                                          @PathVariable Integer id,
                                          @RequestBody TarifaEntity tarifa) {
        try {
            Map<String, Object> nueva = alojamientoServicio.agregarTarifa(usuario, id, tarifa);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Bloquear fechas
    @PostMapping("/{id}/bloqueos")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> createBloqueo(@AuthenticationPrincipal UsuarioToken usuario,
                                           @PathVariable Integer id,
                                           @RequestBody BloqueoEntity bloqueo) {
        try {
            Map<String, Object> nuevo = alojamientoServicio.agregarBloqueo(usuario, id, bloqueo);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Ejecutar el procedimiento almacenado sp_calcular_distancias_poi para este alojamiento
    @PostMapping("/{id}/distancias")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> recalcularDistancias(@AuthenticationPrincipal UsuarioToken usuario,
                                                  @PathVariable Integer id) {
        try {
            List<Map<String, Object>> distancias = alojamientoServicio.recalcularDistancias(usuario, id);
            return ResponseEntity.ok(distancias);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }
}
