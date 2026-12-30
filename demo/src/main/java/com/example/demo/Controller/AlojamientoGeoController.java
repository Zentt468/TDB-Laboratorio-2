package com.example.demo.Controller;

import com.example.demo.DTO.AlojamientoUbicacionDTO;
import com.example.demo.DTO.DistanciaPoiDTO;
import com.example.demo.DTO.PrecioSugeridoDTO;
import com.example.demo.DTO.UbicacionDTO;
import com.example.demo.Entity.AlojamientoEntity;
import com.example.demo.Service.AlojamientoService;
import com.example.demo.Service.GeoService;
import com.example.demo.Service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// Endpoints espaciales de alojamientos (Laboratorio 2, Grupo 4).
// Comparte la ruta /api/alojamientos con AlojamientoController, sin modificarlo.
@RestController
@RequestMapping("/api/alojamientos")
@RequiredArgsConstructor
public class AlojamientoGeoController {

    private final GeoService geoService;
    private final AlojamientoService alojamientoService;
    private final UsuarioService usuarioService;

    //Obtener todos los alojamientos con ubicación en formato GeoJSON (público)
    @GetMapping("/geojson")
    public ResponseEntity<?> getAlojamientosGeoJson() {
        String geojson = geoService.getAlojamientosGeoJson();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
    }

    // TAREA POSTGIS: buscar alojamientos disponibles cerca de un punto del mapa,
    // dentro de un radio (metros) y en un rango de fechas, ordenados por distancia (público)
    @GetMapping("/cercanos")
    public ResponseEntity<?> buscarCercanos(@RequestParam Double lat,
                                            @RequestParam Double lon,
                                            @RequestParam(defaultValue = "2000") Integer radio,
                                            @RequestParam String fechaInicio,
                                            @RequestParam String fechaFin,
                                            @RequestParam(defaultValue = "1") Integer huespedes,
                                            @RequestParam(required = false) String tipo) {
        //Se validan los datos de entrada
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Coordenadas inválidas.");
        }
        if (radio <= 0 || radio > 50000) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("El radio debe estar entre 1 y 50000 metros.");
        }
        if (huespedes <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("La cantidad de huéspedes debe ser un número positivo.");
        }
        java.time.LocalDate inicio;
        java.time.LocalDate fin;
        try {
            inicio = java.time.LocalDate.parse(fechaInicio);
            fin = java.time.LocalDate.parse(fechaFin);
        } catch (java.time.format.DateTimeParseException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Las fechas deben tener formato AAAA-MM-DD.");
        }
        if (!fin.isAfter(inicio)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("La fecha de salida debe ser posterior a la de llegada.");
        }

        String geojson = geoService.buscarCercanos(lat, lon, radio, inicio, fin, huespedes, tipo);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(geojson);
    }

    //Obtener las distancias a los puntos de interés de un alojamiento (público, para la ficha)
    @GetMapping("/{id}/distancias")
    public ResponseEntity<?> getDistancias(@PathVariable Integer id) {
        //Se verifica si el alojamiento existe
        if (!alojamientoService.existsAlojamientoById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Alojamiento no encontrado");
        }
        List<DistanciaPoiDTO> distancias = geoService.getDistancias(id);
        return ResponseEntity.ok(distancias);
    }

    //Ejecutar el procedimiento almacenado que recalcula las distancias del alojamiento
    @PostMapping("/{id}/distancias/recalcular")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> recalcularDistancias(@PathVariable Integer id,
                                                  @AuthenticationPrincipal Jwt jwt) {
        Optional<AlojamientoEntity> existente = alojamientoService.getAlojamientoById(id);
        if (existente.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Alojamiento no encontrado");
        }
        if (!esDuenoOAdmin(existente.get(), jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Solo puedes modificar tus propios alojamientos");
        }
        return ResponseEntity.ok(geoService.recalcularDistancias(id));
    }

    //Precio sugerido por noche según alojamientos similares (mismo tipo y capacidad) a 1 km o menos
    @GetMapping("/precio-sugerido")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> getPrecioSugerido(@RequestParam String tipo,
                                               @RequestParam Integer capacidad,
                                               @RequestParam Double lat,
                                               @RequestParam Double lon,
                                               @RequestParam(required = false) Integer excluirId) {
        if (capacidad <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("La capacidad debe ser un número positivo.");
        }
        Optional<PrecioSugeridoDTO> precio = geoService.getPrecioSugerido(tipo, capacidad, lat, lon, excluirId);
        if (precio.isPresent()) {
            return ResponseEntity.ok(precio.get());
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No se pudo calcular el precio sugerido");
        }
    }

    //Guardar (publicar) un alojamiento con ubicación. El trigger de zonificación puede rechazarlo
    @PostMapping("/con-ubicacion")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> saveConUbicacion(@RequestBody AlojamientoUbicacionDTO alojamiento,
                                              @AuthenticationPrincipal Jwt jwt) {
        if (alojamiento.getLat() == null || alojamiento.getLon() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Debes indicar la ubicación (lat y lon).");
        }
        //Igual que en AlojamientoController: un anfitrión solo publica a su nombre
        if (!usuarioService.esAdmin(jwt) || alojamiento.getId_usuario() == null) {
            alojamiento.setId_usuario(usuarioService.getIdUsuarioActual(jwt));
        }
        try {
            Integer idNuevo = geoService.saveConUbicacion(alojamiento);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "mensaje", "Alojamiento creado exitosamente.",
                    "id_alojamiento", idNuevo));
        } catch (DataAccessException e) {
            // Aquí llega el mensaje del trigger de zonificación municipal
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", geoService.mensajeError(e)));
        }
    }

    //Cambiar la ubicación de un alojamiento (dueño o admin). El trigger de zonificación puede rechazarlo
    @PutMapping("/{id}/ubicacion")
    @PreAuthorize("hasRole('ROLE_ANFITRION') or hasRole('ROLE_ADMIN')")
    public ResponseEntity<?> updateUbicacion(@PathVariable Integer id,
                                             @RequestBody UbicacionDTO ubicacion,
                                             @AuthenticationPrincipal Jwt jwt) {
        Optional<AlojamientoEntity> existente = alojamientoService.getAlojamientoById(id);
        if (existente.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Alojamiento no encontrado");
        }
        if (!esDuenoOAdmin(existente.get(), jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Solo puedes modificar tus propios alojamientos");
        }
        if (ubicacion.getLat() == null || ubicacion.getLon() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Debes indicar lat y lon.");
        }
        try {
            geoService.updateUbicacion(id, ubicacion.getLat(), ubicacion.getLon());
            return ResponseEntity.ok("Ubicación actualizada exitosamente.");
        } catch (DataAccessException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", geoService.mensajeError(e)));
        }
    }

    private boolean esDuenoOAdmin(AlojamientoEntity alojamiento, Jwt jwt) {
        if (usuarioService.esAdmin(jwt)) {
            return true;
        }
        return alojamiento.getId_usuario().equals(usuarioService.getIdUsuarioActual(jwt));
    }
}
