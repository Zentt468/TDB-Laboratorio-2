package com.example.demo.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Ubicación GPS: latitud y longitud (WGS84)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UbicacionDTO {
    private Double lat;
    private Double lon;
}
