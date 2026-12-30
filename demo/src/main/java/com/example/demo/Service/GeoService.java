package com.example.demo.Service;

import com.example.demo.DTO.AlojamientoUbicacionDTO;
import com.example.demo.DTO.DistanciaPoiDTO;
import com.example.demo.DTO.PrecioSugeridoDTO;
import com.example.demo.Repository.GeoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// Lógica de las funcionalidades espaciales del Laboratorio 2 (Grupo 4)
@Service
@RequiredArgsConstructor
public class GeoService {

    private final GeoRepository geoRepository;

    //Obtener todos los alojamientos con ubicación (GeoJSON)
    public String getAlojamientosGeoJson() {
        return geoRepository.findAlojamientosGeoJson();
    }

    //Buscar alojamientos disponibles cerca de un punto, ordenados por distancia (GeoJSON)
    public String buscarCercanos(Double lat, Double lon, Integer radio, java.time.LocalDate fechaInicio,
                                 java.time.LocalDate fechaFin, Integer huespedes, String tipo) {
        // Si el tipo viene vacío se busca en todos los tipos
        if (tipo != null && tipo.trim().isEmpty()) {
            tipo = null;
        }
        return geoRepository.findCercanosDisponibles(lat, lon, radio, fechaInicio, fechaFin, huespedes, tipo);
    }

    //Obtener las distancias a los puntos de interés de un alojamiento
    public List<DistanciaPoiDTO> getDistancias(Integer idAlojamiento) {
        return geoRepository.findDistanciasByAlojamiento(idAlojamiento);
    }

    //Recalcular las distancias de un alojamiento (procedimiento almacenado)
    public List<DistanciaPoiDTO> recalcularDistancias(Integer idAlojamiento) {
        geoRepository.calcularDistancias(idAlojamiento);
        return geoRepository.findDistanciasByAlojamiento(idAlojamiento);
    }

    //Recalcular las distancias de todos los alojamientos
    public void recalcularDistanciasTodos() {
        geoRepository.calcularDistanciasTodos();
    }

    //Precio sugerido según alojamientos similares a 1 km
    public Optional<PrecioSugeridoDTO> getPrecioSugerido(String tipo, Integer capacidad, Double lat, Double lon, Integer excluirId) {
        Optional<PrecioSugeridoDTO> resultado = geoRepository.findPrecioSugerido(tipo, capacidad, lat, lon, excluirId);
        if (resultado.isPresent()) {
            resultado.get().setTipo_alojamiento(tipo);
            resultado.get().setCapacidad(capacidad);
            resultado.get().setRadio_m(1000);
        }
        return resultado;
    }

    //Guardar un alojamiento con ubicación (puede ser rechazado por el trigger de zonificación)
    public Integer saveConUbicacion(AlojamientoUbicacionDTO alojamiento) {
        return geoRepository.saveConUbicacion(alojamiento);
    }

    //Cambiar la ubicación de un alojamiento
    public void updateUbicacion(Integer idAlojamiento, Double lat, Double lon) {
        geoRepository.updateUbicacion(idAlojamiento, lat, lon);
    }

    //Puntos de interés (GeoJSON)
    public String getPuntosInteresGeoJson(String categoria) {
        if (categoria != null && categoria.trim().isEmpty()) {
            categoria = null;
        }
        if (categoria != null) {
            categoria = categoria.trim().toUpperCase();
        }
        return geoRepository.findPuntosInteresGeoJson(categoria);
    }

    //Crear un punto de interés. Devuelve null si la categoría no existe
    public Integer savePuntoInteres(String nombre, String categoria, Double lat, Double lon) {
        return geoRepository.savePuntoInteres(nombre, categoria.trim().toUpperCase(), lat, lon);
    }

    //Barrios (GeoJSON)
    public String getBarriosGeoJson() {
        return geoRepository.findBarriosGeoJson();
    }

    //Zonas restringidas (GeoJSON)
    public String getZonasRestringidasGeoJson() {
        return geoRepository.findZonasRestringidasGeoJson();
    }

    //Crear una zona restringida desde un GeoJSON Feature
    public Integer saveZonaRestringida(String featureGeoJson) {
        return geoRepository.saveZonaRestringida(featureGeoJson);
    }

    //Presión turística de un mes "AAAA-MM" (GeoJSON de la vista materializada)
    public String getPresionTuristicaGeoJson(String mes) {
        java.time.LocalDate primerDia = java.time.LocalDate.parse(mes + "-01");
        return geoRepository.findPresionTuristicaGeoJson(primerDia);
    }

    //Meses disponibles en la vista materializada
    public List<String> getMesesPresionTuristica() {
        return geoRepository.findMesesPresionTuristica();
    }

    //Refrescar la vista materializada
    public void refrescarPresionTuristica() {
        geoRepository.refrescarPresionTuristica();
    }

    //Obtiene el mensaje que escribió el trigger (RAISE EXCEPTION), sin "ERROR:" ni las líneas de contexto
    public String mensajeError(DataAccessException e) {
        String mensaje = e.getMostSpecificCause().getMessage();
        if (mensaje == null) {
            return "Error en la base de datos";
        }
        int salto = mensaje.indexOf('\n');
        if (salto >= 0) {
            mensaje = mensaje.substring(0, salto);
        }
        if (mensaje.startsWith("ERROR: ")) {
            mensaje = mensaje.substring(7);
        }
        return mensaje.trim();
    }
}
