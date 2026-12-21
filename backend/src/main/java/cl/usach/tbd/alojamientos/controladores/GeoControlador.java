package cl.usach.tbd.alojamientos.controladores;

import cl.usach.tbd.alojamientos.entidades.PuntoInteresEntity;
import cl.usach.tbd.alojamientos.entidades.ZonaRestringidaEntity;
import cl.usach.tbd.alojamientos.servicios.GeoServicio;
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
@RequestMapping("/api")
public class GeoControlador {

    @Autowired
    private GeoServicio geoServicio;

    // Obtener las categorías de puntos de interés - pública
    @GetMapping("/categorias")
    public ResponseEntity<?> getCategorias() {
        try {
            List<Map<String, Object>> categorias = geoServicio.categorias();
            return ResponseEntity.ok(categorias);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener los puntos de interés (GeoJSON), opcionalmente por categoría - pública
    @GetMapping("/puntos-interes")
    public ResponseEntity<?> getPuntosInteres(@RequestParam(required = false) String categoria) {
        try {
            Map<String, Object> geojson = geoServicio.puntosInteres(categoria);
            return ResponseEntity.ok(geojson);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Crear un punto de interés (un trigger recalcula las distancias)
    @PostMapping("/puntos-interes")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN')")
    public ResponseEntity<?> createPuntoInteres(@RequestBody PuntoInteresEntity punto) {
        try {
            Map<String, Object> nuevo = geoServicio.crearPuntoInteres(punto);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener los polígonos de barrios (GeoJSON) - pública
    @GetMapping("/barrios")
    public ResponseEntity<?> getBarrios() {
        try {
            Map<String, Object> geojson = geoServicio.barrios();
            return ResponseEntity.ok(geojson);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener las zonas restringidas (GeoJSON) - pública
    @GetMapping("/zonas-restringidas")
    public ResponseEntity<?> getZonasRestringidas() {
        try {
            Map<String, Object> geojson = geoServicio.zonasRestringidas();
            return ResponseEntity.ok(geojson);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Crear una zona restringida (GeoJSON Polygon)
    @PostMapping("/zonas-restringidas")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN')")
    public ResponseEntity<?> createZonaRestringida(@RequestBody ZonaRestringidaEntity zona) {
        try {
            Map<String, Object> nueva = geoServicio.crearZonaRestringida(zona);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Mapa de presión turística por barrio para un mes (vista materializada, GeoJSON)
    @GetMapping("/mapa/presion-turistica")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> getPresionTuristica(@RequestParam String mes) {
        try {
            Map<String, Object> geojson = geoServicio.presionTuristica(mes);
            return ResponseEntity.ok(geojson);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Meses disponibles en la vista materializada
    @GetMapping("/mapa/meses")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION')")
    public ResponseEntity<?> getMeses() {
        try {
            List<Map<String, Object>> meses = geoServicio.mesesPresionTuristica();
            return ResponseEntity.ok(meses);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }
}
