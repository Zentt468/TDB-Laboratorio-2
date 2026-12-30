package com.example.demo.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// Datos para publicar un alojamiento CON ubicación (lat/lon).
// Tiene los mismos campos que AlojamientoEntity más la ubicación.
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlojamientoUbicacionDTO {
    private Integer id_usuario;
    private String titulo;
    private String tipo_alojamiento;
    private String direccion;
    private Integer capacidad;
    private Integer estadia_min;
    private Integer precio_noche;
    private String politica_cancel;
    private String ciudad;
    private String imagenUrl;
    private Double lat;
    private Double lon;
}
