package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Tareas de mantenimiento que solo puede ejecutar el administrador.
 */
@Repository
public class AdminRepositorio {

    @Autowired
    private DataSource dataSource;

    /** Vuelve a calcular la vista materializada con los datos actuales. */
    public void refrescarPresionTuristica() throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("REFRESH MATERIALIZED VIEW mv_presion_turistica_barrio")) {
            ps.execute();
        }
    }

    /** Ejecuta el procedimiento almacenado para todos los alojamientos. */
    public void recalcularTodasLasDistancias() throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("CALL sp_calcular_distancias_todos()")) {
            ps.execute();
        }
    }

    /** Marca como COMPLETADA toda reserva confirmada cuyo check-out ya pasó. Devuelve cuántas cambió. */
    public int completarReservasTerminadas() throws SQLException {
        String sql = "UPDATE reserva SET estado = 'COMPLETADA' WHERE estado = 'CONFIRMADA' AND fecha_fin <= CURRENT_DATE";
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return ps.executeUpdate();
        }
    }
}
