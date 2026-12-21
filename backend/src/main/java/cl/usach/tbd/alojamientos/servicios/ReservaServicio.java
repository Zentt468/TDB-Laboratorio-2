package cl.usach.tbd.alojamientos.servicios;

import cl.usach.tbd.alojamientos.entidades.PagoEntity;
import cl.usach.tbd.alojamientos.entidades.ResenaEntity;
import cl.usach.tbd.alojamientos.entidades.ReservaEntity;
import cl.usach.tbd.alojamientos.repositorios.ReservaRepositorio;
import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import cl.usach.tbd.alojamientos.util.Validar;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Reglas de negocio de reservas, pagos y reseñas.
 * La disponibilidad y el monto los controla la base de datos (trigger trg_validar_reserva).
 */
@Service
public class ReservaServicio {

    @Autowired
    private ReservaRepositorio reservaRepositorio;

    public Map<String, Object> crear(UsuarioToken huesped, ReservaEntity reserva) throws SQLException {
        int alojamientoId = Validar.entero(reserva.getAlojamientoId(), "alojamiento_id", 1);
        Date inicio = Validar.fecha(reserva.getFechaInicio(), "fecha_inicio");
        Date fin = Validar.fecha(reserva.getFechaFin(), "fecha_fin");
        int cantidad = Validar.entero(reserva.getCantidadHuespedes(), "cantidad_huespedes", 1);

        if (!fin.after(inicio)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la fecha de inicio");
        }
        return reservaRepositorio.crear(alojamientoId, huesped.getId(), inicio, fin, cantidad);
    }

    /** El huésped ve sus reservas, el anfitrión las de sus alojamientos y el admin todas. */
    public List<Map<String, Object>> listar(UsuarioToken usuario) throws SQLException {
        if (usuario.getRol().equals("HUESPED")) {
            return reservaRepositorio.listarPorHuesped(usuario.getId());
        }
        if (usuario.getRol().equals("ANFITRION")) {
            return reservaRepositorio.listarPorAnfitrion(usuario.getId());
        }
        return reservaRepositorio.listarTodas();
    }

    /** Solo la puede ver el huésped, el anfitrión del alojamiento o un admin. */
    public Map<String, Object> detalle(UsuarioToken usuario, int id) throws SQLException {
        Map<String, Object> reserva = buscar(id);
        boolean esHuesped = UtilJdbc.entero(reserva, "huesped_id") == usuario.getId();
        boolean esAnfitrion = UtilJdbc.entero(reserva, "anfitrion_id") == usuario.getId();
        if (!esHuesped && !esAnfitrion && !usuario.esAdmin()) {
            throw new SecurityException("No tiene acceso a esta reserva");
        }
        return reserva;
    }

    public Map<String, Object> cancelar(UsuarioToken usuario, int id) throws SQLException {
        Map<String, Object> reserva = detalle(usuario, id);
        String estado = (String) reserva.get("estado");
        if (!estado.equals("PENDIENTE") && !estado.equals("CONFIRMADA")) {
            throw new IllegalStateException("No se puede cancelar una reserva " + estado);
        }
        reservaRepositorio.cambiarEstado(id, "CANCELADA");
        return reservaRepositorio.buscarPorId(id);
    }

    public Map<String, Object> pagar(UsuarioToken huesped, int id, PagoEntity pago) throws SQLException {
        Map<String, Object> reserva = buscar(id);
        if (UtilJdbc.entero(reserva, "huesped_id") != huesped.getId()) {
            throw new SecurityException("Solo el huésped que hizo la reserva puede pagarla");
        }
        String metodo = Validar.texto(pago.getMetodo(), "metodo").toUpperCase();
        Validar.opcion(metodo, "metodo", new String[]{"TARJETA_CREDITO", "TARJETA_DEBITO", "TRANSFERENCIA"});

        Map<String, Object> pagoGuardado = reservaRepositorio.pagar(id, metodo);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("pago", pagoGuardado);
        respuesta.put("reserva", reservaRepositorio.buscarPorId(id));
        return respuesta;
    }

    public Map<String, Object> resenar(UsuarioToken huesped, int id, ResenaEntity resena) throws SQLException {
        Map<String, Object> reserva = buscar(id);
        if (UtilJdbc.entero(reserva, "huesped_id") != huesped.getId()) {
            throw new SecurityException("Solo el huésped de la reserva puede dejar una reseña");
        }
        int calificacion = Validar.entero(resena.getCalificacion(), "calificacion", 1);
        if (calificacion > 5) {
            throw new IllegalArgumentException("La calificación debe estar entre 1 y 5");
        }
        String comentario = Validar.textoOpcional(resena.getComentario());
        return reservaRepositorio.crearResena(id, calificacion, comentario);
    }

    private Map<String, Object> buscar(int id) throws SQLException {
        Map<String, Object> reserva = reservaRepositorio.buscarPorId(id);
        if (reserva == null) {
            throw new NoSuchElementException("La reserva no existe");
        }
        return reserva;
    }
}
