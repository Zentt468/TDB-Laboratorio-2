package cl.usach.tbd.alojamientos.repositorios;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import javax.sql.DataSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Acceso a las tablas reserva, pago y resena.
 */
@Repository
public class ReservaRepositorio {

    @Autowired
    private DataSource dataSource;

    private static final String COLUMNAS =
            "r.id, r.alojamiento_id, a.titulo AS alojamiento, r.huesped_id, u.nombre AS huesped, "
            + "a.anfitrion_id, r.fecha_inicio, r.fecha_fin, (r.fecha_fin - r.fecha_inicio) AS noches, "
            + "r.cantidad_huespedes, r.monto_total, r.estado, r.creado_en, "
            + "(SELECT re.id FROM resena re WHERE re.reserva_id = r.id) AS resena_id ";

    private static final String DESDE =
            "FROM reserva r "
            + "JOIN alojamiento a ON a.id = r.alojamiento_id "
            + "JOIN usuario u ON u.id = r.huesped_id ";

    /**
     * Crea una reserva PENDIENTE. El trigger trg_validar_reserva revisa que no haya choque de fechas,
     * que se respete la capacidad y calcula el monto_total.
     */
    public Map<String, Object> crear(int alojamientoId, int huespedId, Date inicio, Date fin, int cantidad) throws SQLException {
        String sql = "INSERT INTO reserva (alojamiento_id, huesped_id, fecha_inicio, fecha_fin, cantidad_huespedes) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id";

        int id;
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, alojamientoId);
            ps.setInt(2, huespedId);
            ps.setDate(3, inicio);
            ps.setDate(4, fin);
            ps.setInt(5, cantidad);
            ResultSet rs = ps.executeQuery();
            rs.next();
            id = rs.getInt("id");
        }
        return buscarPorId(id);
    }

    public Map<String, Object> buscarPorId(int id) throws SQLException {
        String sql = "SELECT " + COLUMNAS + DESDE + "WHERE r.id = ?";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return UtilJdbc.filaAMapa(rs);
            }
            return null;
        }
    }

    public List<Map<String, Object>> listarPorHuesped(int huespedId) throws SQLException {
        String sql = "SELECT " + COLUMNAS + DESDE + "WHERE r.huesped_id = ? ORDER BY r.fecha_inicio DESC";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, huespedId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> listarPorAnfitrion(int anfitrionId) throws SQLException {
        String sql = "SELECT " + COLUMNAS + DESDE + "WHERE a.anfitrion_id = ? ORDER BY r.fecha_inicio DESC";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, anfitrionId);
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public List<Map<String, Object>> listarTodas() throws SQLException {
        String sql = "SELECT " + COLUMNAS + DESDE + "ORDER BY r.fecha_inicio DESC";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            return UtilJdbc.filasALista(ps.executeQuery());
        }
    }

    public void cambiarEstado(int id, String estado) throws SQLException {
        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE reserva SET estado = ? WHERE id = ?")) {
            ps.setString(1, estado);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    /**
     * Registra el pago y confirma la reserva en UNA SOLA TRANSACCIÓN:
     * si algo falla, no queda ni el pago ni el cambio de estado (rollback).
     */
    public Map<String, Object> pagar(int reservaId, String metodo) throws SQLException {
        Connection con = dataSource.getConnection();
        try {
            con.setAutoCommit(false);   // inicio de la transacción

            // FOR UPDATE bloquea la fila para que dos pagos simultáneos no se crucen
            PreparedStatement consulta = con.prepareStatement(
                    "SELECT monto_total, estado FROM reserva WHERE id = ? FOR UPDATE");
            consulta.setInt(1, reservaId);
            ResultSet rs = consulta.executeQuery();
            if (!rs.next()) {
                throw new NoSuchElementException("La reserva no existe");
            }
            BigDecimal monto = rs.getBigDecimal("monto_total");
            String estado = rs.getString("estado");
            if (!estado.equals("PENDIENTE")) {
                throw new IllegalStateException("Solo se pueden pagar reservas PENDIENTES (estado actual: " + estado + ")");
            }

            PreparedStatement insertarPago = con.prepareStatement(
                    "INSERT INTO pago (reserva_id, monto, metodo) VALUES (?, ?, ?) RETURNING id, monto, metodo, estado, fecha");
            insertarPago.setInt(1, reservaId);
            insertarPago.setBigDecimal(2, monto);
            insertarPago.setString(3, metodo);
            ResultSet rsPago = insertarPago.executeQuery();
            rsPago.next();
            Map<String, Object> pago = UtilJdbc.filaAMapa(rsPago);

            PreparedStatement confirmar = con.prepareStatement(
                    "UPDATE reserva SET estado = 'CONFIRMADA' WHERE id = ?");
            confirmar.setInt(1, reservaId);
            confirmar.executeUpdate();

            con.commit();               // fin de la transacción: se guardan ambos cambios
            return pago;
        } catch (SQLException | RuntimeException e) {
            con.rollback();             // se deshace todo
            throw e;
        } finally {
            con.setAutoCommit(true);
            con.close();
        }
    }

    /** El trigger trg_validar_resena revisa que la estadía esté pagada y terminada. */
    public Map<String, Object> crearResena(int reservaId, int calificacion, String comentario) throws SQLException {
        String sql = "INSERT INTO resena (reserva_id, calificacion, comentario) VALUES (?, ?, ?) "
                + "RETURNING id, reserva_id, calificacion, comentario, fecha";

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, reservaId);
            ps.setInt(2, calificacion);
            ps.setString(3, comentario);
            ResultSet rs = ps.executeQuery();
            rs.next();
            return UtilJdbc.filaAMapa(rs);
        }
    }
}
