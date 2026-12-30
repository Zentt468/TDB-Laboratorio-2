package com.example.demo.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Datos para crear un punto de interés (categoria: METRO, PLAYA o MUSEO)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PuntoInteresDTO {
    private String nombre;
    private String categoria;
    private Double lat;
    private Double lon;
}
