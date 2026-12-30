package com.example.demo.DTO;

import lombok.Builder;
import lombok.Data;

// Resultado de la función fn_precio_sugerido
@Data
@Builder
public class PrecioSugeridoDTO {
    private Integer precio_sugerido;     // promedio de los similares (null si no hay)
    private Integer cantidad_similares;
    private Integer precio_minimo;
    private Integer precio_maximo;
    private String tipo_alojamiento;
    private Integer capacidad;
    private Integer radio_m;
}
