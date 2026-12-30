package com.example.demo.Repository.RowMapper;

import com.example.demo.DTO.DistanciaPoiDTO;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

public class DistanciaPoiRowMapper implements RowMapper<DistanciaPoiDTO> {
    //Toma los datos de la base de datos y los mapea a un objeto DistanciaPoiDTO
    @Override
    public DistanciaPoiDTO mapRow(ResultSet rs, int rowNum) throws SQLException {
        return DistanciaPoiDTO.builder()
                .categoria(rs.getString("categoria"))
                .punto_interes(rs.getString("punto_interes"))
                .distancia_m(rs.getDouble("distancia_m"))
                .build();
    }
}
