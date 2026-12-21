package cl.usach.tbd.alojamientos.servicios;

import cl.usach.tbd.alojamientos.repositorios.AdminRepositorio;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AdminServicio {

    @Autowired
    private AdminRepositorio adminRepositorio;

    public Map<String, Object> refrescarVista() throws SQLException {
        adminRepositorio.refrescarPresionTuristica();
        return mensaje("Vista materializada mv_presion_turistica_barrio actualizada");
    }

    public Map<String, Object> recalcularDistancias() throws SQLException {
        adminRepositorio.recalcularTodasLasDistancias();
        return mensaje("Distancias a puntos de interés recalculadas para todos los alojamientos");
    }

    public Map<String, Object> completarReservas() throws SQLException {
        int cantidad = adminRepositorio.completarReservasTerminadas();
        Map<String, Object> respuesta = mensaje("Reservas marcadas como COMPLETADA");
        respuesta.put("cantidad", cantidad);
        return respuesta;
    }

    private Map<String, Object> mensaje(String texto) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", texto);
        return respuesta;
    }
}
