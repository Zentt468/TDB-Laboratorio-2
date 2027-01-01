package com.example.demo.DTO;

import lombok.Builder;
import lombok.Data;

// Distancia de un alojamiento al punto de interés más cercano de una categoría
@Data
@Builder
public class DistanciaPoiDTO {
    private String categoria;
    private String punto_interes;
    private Double distancia_m;
}
