package com.example.demo.Controller;

import com.example.demo.DTO.PuntoInteresDTO;
import com.example.demo.Service.GeoService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

// Datos geográficos de apoyo y mapa de presión turística (Laboratorio 2, Grupo 4).
// Las consultas GET de mapas son públicas; las que modifican datos son solo para ADMIN.
@RestController
@RequestMapping("/api/geo")
@RequiredArgsConstructor
public class GeoController {

    private final GeoService geoService;

    //Obtener los puntos de interés (GeoJSON), opcionalmente por categoría: METRO, PLAYA, MUSEO
    @GetMapping("/puntos-interes")
    public ResponseEntity<?> getPuntosInteres(@RequestParam(required = false) String categoria) {
        String geojson = geoService.getPuntosInteresGeoJson(categoria);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
    }

    //Crear un punto de interés (el trigger recalcula las distancias de todos los alojamientos)
    @PostMapping("/puntos-interes")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> savePuntoInteres(@RequestBody PuntoInteresDTO punto) {
        if (punto.getNombre() == null || punto.getCategoria() == null || punto.getLat() == null || punto.getLon() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Debes indicar nombre, categoria, lat y lon.");
        }
        Integer idNuevo = geoService.savePuntoInteres(punto.getNombre(), punto.getCategoria(), punto.getLat(), punto.getLon());
        if (idNuevo == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("La categoría no existe (usa METRO, PLAYA o MUSEO).");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "mensaje", "Punto de interés creado exitosamente.",
                "id_punto", idNuevo));
    }

    //Obtener los polígonos de barrios (GeoJSON)
    @GetMapping("/barrios")
    public ResponseEntity<?> getBarrios() {
        String geojson = geoService.getBarriosGeoJson();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
    }

    //Obtener las zonas con restricción municipal (GeoJSON)
    @GetMapping("/zonas-restringidas")
    public ResponseEntity<?> getZonasRestringidas() {
        String geojson = geoService.getZonasRestringidasGeoJson();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
    }

    //Crear una zona restringida. El cuerpo es un GeoJSON Feature con geometría Polygon:
    // {"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[lon,lat],...]]},
    //  "properties":{"nombre":"...","comuna":"...","normativa":"..."}}
    @PostMapping("/zonas-restringidas")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> saveZonaRestringida(@RequestBody String featureGeoJson) {
        try {
            Integer idNuevo = geoService.saveZonaRestringida(featureGeoJson);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "mensaje", "Zona restringida creada exitosamente.",
                    "id_zona", idNuevo));
        } catch (DataAccessException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", geoService.mensajeError(e)));
        }
    }

    //Mapa de presión turística por barrio para un mes (vista materializada, GeoJSON)
    @GetMapping("/presion-turistica")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> getPresionTuristica(@RequestParam String mes) {
        try {
            String geojson = geoService.getPresionTuristicaGeoJson(mes);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
        } catch (java.time.format.DateTimeParseException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("El mes debe tener formato AAAA-MM.");
        }
    }

    //Meses disponibles en la vista materializada
    @GetMapping("/presion-turistica/meses")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> getMesesPresionTuristica() {
        List<String> meses = geoService.getMesesPresionTuristica();
        return ResponseEntity.ok(meses);
    }

    //Refrescar la vista materializada de presión turística
    @PostMapping("/presion-turistica/refrescar")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> refrescarPresionTuristica() {
        geoService.refrescarPresionTuristica();
        return ResponseEntity.ok(Map.of("mensaje", "Vista materializada actualizada."));
    }

    //Recalcular las distancias a los puntos de interés de todos los alojamientos (procedimiento almacenado)
    @PostMapping("/distancias/recalcular")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> recalcularDistanciasTodos() {
        geoService.recalcularDistanciasTodos();
        return ResponseEntity.ok(Map.of("mensaje", "Distancias recalculadas para todos los alojamientos."));
    }
}
