package cl.usach.tbd.alojamientos.util;


import java.sql.Date;

/**
 * Validaciones de los datos que llegan a la API.
 * Si un dato no es válido se lanza IllegalArgumentException con un mensaje claro
 * (el controlador la transforma en un 400 BAD_REQUEST).
 */
public class Validar {

    public static String texto(String valor, String campo) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException("El campo '" + campo + "' es obligatorio");
        }
        return valor.trim();
    }

    /** Devuelve null si viene vacío. */
    public static String textoOpcional(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return null;
        }
        return valor.trim();
    }

    public static int entero(Integer valor, String campo, int minimo) {
        if (valor == null) {
            throw new IllegalArgumentException("El campo '" + campo + "' es obligatorio");
        }
        if (valor < minimo) {
            throw new IllegalArgumentException("El campo '" + campo + "' debe ser mayor o igual a " + minimo);
        }
        return valor;
    }

    public static double decimal(Double valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException("El campo '" + campo + "' es obligatorio");
        }
        return valor;
    }

    /** Convierte un texto "AAAA-MM-DD" en fecha SQL. */
    public static Date fecha(String valor, String campo) {
        texto(valor, campo);
        try {
            return Date.valueOf(valor.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El campo '" + campo + "' debe tener formato AAAA-MM-DD");
        }
    }

    public static void coordenadas(double lat, double lon) {
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            throw new IllegalArgumentException("Coordenadas inválidas (lat entre -90 y 90, lon entre -180 y 180)");
        }
    }

    /** Revisa que el valor sea una de las opciones permitidas. */
    public static void opcion(String valor, String campo, String[] opciones) {
        for (int i = 0; i < opciones.length; i++) {
            if (opciones[i].equals(valor)) {
                return;
            }
        }
        throw new IllegalArgumentException("Valor inválido para '" + campo + "': " + valor);
    }
}
