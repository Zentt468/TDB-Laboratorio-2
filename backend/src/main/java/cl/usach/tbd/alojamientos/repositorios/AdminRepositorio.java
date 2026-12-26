package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;


@Repository
public class AdminRepositorio {

    @Autowired
    private DataSource dataSource;

    
    public void refrescarPresionTuristica() throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio")) {
            ps.execute();
        }
    }

   
    public void recalcularTodasLasDistancias() throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("CALL sp_calcular_distancias_todos()")) {
            ps.execute();
        }
    }

    public int completarReservasTerminadas() throws SQLException {
        String sql = "UPDATE reserva SET estado = 'COMPLETADA' WHERE estado = 'CONFIRMADA' AND fecha_fin <= CURRENT_DATE";
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return ps.executeUpdate();
        }
    }
}
