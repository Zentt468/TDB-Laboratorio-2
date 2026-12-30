package com.example.demo.Repository.RowMapper;

import com.example.demo.DTO.PrecioSugeridoDTO;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

public class PrecioSugeridoRowMapper implements RowMapper<PrecioSugeridoDTO> {
    //Toma el resultado de fn_precio_sugerido y lo mapea a un objeto PrecioSugeridoDTO
    @Override
    public PrecioSugeridoDTO mapRow(ResultSet rs, int rowNum) throws SQLException {
        return PrecioSugeridoDTO.builder()
                .precio_sugerido(enteroONulo(rs, "precio_sugerido"))
                .cantidad_similares(rs.getInt("cantidad_similares"))
                .precio_minimo(enteroONulo(rs, "precio_minimo"))
                .precio_maximo(enteroONulo(rs, "precio_maximo"))
                .build();
    }

    // Si no hay alojamientos similares, el promedio, mínimo y máximo vienen NULL
    private Integer enteroONulo(ResultSet rs, String columna) throws SQLException {
        if (rs.getObject(columna) == null) {
            return null;
        }
        return rs.getInt(columna);
    }
}
