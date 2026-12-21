package cl.usach.tbd.alojamientos.servicios;

import cl.usach.tbd.alojamientos.entidades.AlojamientoEntity;
import cl.usach.tbd.alojamientos.entidades.BloqueoEntity;
import cl.usach.tbd.alojamientos.entidades.TarifaEntity;
import cl.usach.tbd.alojamientos.repositorios.AlojamientoRepositorio;
import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import cl.usach.tbd.alojamientos.util.Validar;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Reglas de negocio de los alojamientos: validaciones y permisos (dueño o administrador).
 */
@Service
public class AlojamientoServicio {

    private static final String[] TIPOS = {"DEPARTAMENTO", "CABANA", "CASA"};
    private static final int RADIO_MAXIMO = 50000;   // 50 km

    @Autowired
    private AlojamientoRepositorio alojamientoRepositorio;

    /** Búsqueda por punto, radio y fechas (tarea PostGIS con ST_DWithin). */
    public Map<String, Object> buscar(double lat, double lon, int radio, String inicioTexto, String finTexto,
                                      int huespedes, String tipo) throws SQLException {
        Validar.coordenadas(lat, lon);
        if (radio <= 0 || radio > RADIO_MAXIMO) {
            throw new IllegalArgumentException("El radio debe estar entre 1 y " + RADIO_MAXIMO + " metros");
        }

        Date inicio = Validar.fecha(inicioTexto, "inicio");
        Date fin = Validar.fecha(finTexto, "fin");
        if (!fin.after(inicio)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la fecha de inicio");
        }
        if (huespedes < 1) {
            throw new IllegalArgumentException("La cantidad de huéspedes debe ser al menos 1");
        }

        tipo = Validar.textoOpcional(tipo);
        if (tipo != null) {
            tipo = tipo.toUpperCase();
            Validar.opcion(tipo, "tipo", TIPOS);
        }

        return alojamientoRepositorio.buscarDisponibles(lat, lon, radio, inicio, fin, huespedes, tipo);
    }

    public Map<String, Object> listarActivos() throws SQLException {
        return alojamientoRepositorio.listarActivos();
    }

    /** Ficha completa: datos + distancias a puntos de interés + tarifas + fechas ocupadas. */
    public Optional<Map<String, Object>> buscarPorId(int id) throws SQLException {
        Map<String, Object> alojamiento = alojamientoRepositorio.buscarPorId(id);
        if (alojamiento == null) {
            return Optional.empty();
        }
        alojamiento.put("distancias", alojamientoRepositorio.distanciasPuntosInteres(id));
        alojamiento.put("tarifas", alojamientoRepositorio.tarifas(id));
        alojamiento.put("bloqueos", alojamientoRepositorio.bloqueos(id));
        alojamiento.put("fechas_ocupadas", alojamientoRepositorio.fechasOcupadas(id));
        return Optional.of(alojamiento);
    }

    public List<Map<String, Object>> resenas(int id) throws SQLException {
        verificarQueExiste(id);
        return alojamientoRepositorio.resenas(id);
    }

    public List<Map<String, Object>> misAlojamientos(UsuarioToken usuario) throws SQLException {
        return alojamientoRepositorio.listarPorAnfitrion(usuario.getId());
    }

    /** Al insertar, los triggers validan la zonificación, asignan el barrio y calculan las distancias. */
    public Map<String, Object> crear(UsuarioToken usuario, AlojamientoEntity alojamiento) throws SQLException {
        validarDatos(alojamiento);
        int id = alojamientoRepositorio.crear(usuario.getId(), alojamiento);
        return buscarPorId(id).get();
    }

    public Map<String, Object> actualizar(UsuarioToken usuario, int id, AlojamientoEntity alojamiento) throws SQLException {
        verificarDueno(usuario, id);
        validarDatos(alojamiento);

        String estado = Validar.textoOpcional(alojamiento.getEstado());
        if (estado == null) {
            estado = "ACTIVO";
        }
        estado = estado.toUpperCase();
        Validar.opcion(estado, "estado", new String[]{"ACTIVO", "INACTIVO"});
        alojamiento.setEstado(estado);

        alojamientoRepositorio.actualizar(id, alojamiento);
        return buscarPorId(id).get();
    }

    public void desactivar(UsuarioToken usuario, int id) throws SQLException {
        verificarDueno(usuario, id);
        alojamientoRepositorio.cambiarEstado(id, "INACTIVO");
    }

    public Map<String, Object> agregarTarifa(UsuarioToken usuario, int id, TarifaEntity tarifa) throws SQLException {
        verificarDueno(usuario, id);
        String nombre = Validar.texto(tarifa.getNombre(), "nombre");
        Date inicio = Validar.fecha(tarifa.getFechaInicio(), "fecha_inicio");
        Date fin = Validar.fecha(tarifa.getFechaFin(), "fecha_fin");
        int precio = Validar.entero(tarifa.getPrecioNoche(), "precio_noche", 1);
        if (fin.before(inicio)) {
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la de inicio");
        }
        return alojamientoRepositorio.agregarTarifa(id, nombre, inicio, fin, precio);
    }

    public Map<String, Object> agregarBloqueo(UsuarioToken usuario, int id, BloqueoEntity bloqueo) throws SQLException {
        verificarDueno(usuario, id);
        Date inicio = Validar.fecha(bloqueo.getFechaInicio(), "fecha_inicio");
        Date fin = Validar.fecha(bloqueo.getFechaFin(), "fecha_fin");
        String motivo = Validar.textoOpcional(bloqueo.getMotivo());
        if (!fin.after(inicio)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la de inicio");
        }
        return alojamientoRepositorio.agregarBloqueo(id, inicio, fin, motivo);
    }

    /** Ejecuta el procedimiento almacenado sp_calcular_distancias_poi para un alojamiento. */
    public List<Map<String, Object>> recalcularDistancias(UsuarioToken usuario, int id) throws SQLException {
        verificarDueno(usuario, id);
        alojamientoRepositorio.recalcularDistancias(id);
        return alojamientoRepositorio.distanciasPuntosInteres(id);
    }

    /**
     * Precio sugerido. Se puede pedir de dos formas:
     *  - alojamientoId                       (usa los datos de ese alojamiento)
     *  - tipo + capacidad + lat + lon        (para un alojamiento que aún no se publica)
     */
    public Map<String, Object> precioSugerido(Integer alojamientoId, String tipo, Integer capacidad,
                                              Double lat, Double lon) throws SQLException {
        int excluirId = 0;

        if (alojamientoId != null) {
            Map<String, Object> alojamiento = alojamientoRepositorio.buscarPorId(alojamientoId);
            if (alojamiento == null) {
                throw new NoSuchElementException("El alojamiento no existe");
            }
            excluirId = alojamientoId;
            tipo = (String) alojamiento.get("tipo");
            capacidad = UtilJdbc.entero(alojamiento, "capacidad");
            lat = UtilJdbc.decimal(alojamiento, "lat");
            lon = UtilJdbc.decimal(alojamiento, "lon");
        } else {
            tipo = Validar.texto(tipo, "tipo").toUpperCase();
            Validar.opcion(tipo, "tipo", TIPOS);
            Validar.entero(capacidad, "capacidad", 1);
            Validar.decimal(lat, "lat");
            Validar.decimal(lon, "lon");
            Validar.coordenadas(lat, lon);
        }

        Map<String, Object> resultado = alojamientoRepositorio.precioSugerido(tipo, capacidad, lat, lon, excluirId);
        resultado.put("tipo", tipo);
        resultado.put("capacidad", capacidad);
        resultado.put("radio_m", 1000);
        if (UtilJdbc.entero(resultado, "cantidad_similares") == 0) {
            resultado.put("mensaje", "No hay alojamientos similares a 1 km o menos para comparar");
        }
        return resultado;
    }

    // ---------------- métodos privados ----------------

    private void verificarQueExiste(int id) throws SQLException {
        if (alojamientoRepositorio.obtenerAnfitrionId(id) == -1) {
            throw new NoSuchElementException("El alojamiento no existe");
        }
    }

    /** Solo el anfitrión dueño (o un ADMIN) puede modificar el alojamiento. */
    private void verificarDueno(UsuarioToken usuario, int id) throws SQLException {
        int anfitrionId = alojamientoRepositorio.obtenerAnfitrionId(id);
        if (anfitrionId == -1) {
            throw new NoSuchElementException("El alojamiento no existe");
        }
        if (anfitrionId != usuario.getId() && !usuario.esAdmin()) {
            throw new SecurityException("Solo el anfitrión dueño puede modificar este alojamiento");
        }
    }

    /** Valida los datos de crear/actualizar y completa los valores por defecto. */
    private void validarDatos(AlojamientoEntity a) {
        a.setTitulo(Validar.texto(a.getTitulo(), "titulo"));
        a.setDescripcion(Validar.textoOpcional(a.getDescripcion()));
        a.setDireccion(Validar.textoOpcional(a.getDireccion()));

        String tipo = Validar.texto(a.getTipo(), "tipo").toUpperCase();
        Validar.opcion(tipo, "tipo", TIPOS);
        a.setTipo(tipo);

        Validar.entero(a.getCapacidad(), "capacidad", 1);
        Validar.entero(a.getPrecioBase(), "precio_base", 1);

        if (a.getDormitorios() == null) {
            a.setDormitorios(1);
        }
        if (a.getBanos() == null) {
            a.setBanos(1);
        }
        Validar.entero(a.getDormitorios(), "dormitorios", 0);
        Validar.entero(a.getBanos(), "banos", 0);

        double lat = Validar.decimal(a.getLat(), "lat");
        double lon = Validar.decimal(a.getLon(), "lon");
        Validar.coordenadas(lat, lon);
    }
}
