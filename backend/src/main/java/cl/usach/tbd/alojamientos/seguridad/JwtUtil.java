package cl.usach.tbd.alojamientos.seguridad;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Creación y validación de JSON Web Tokens (RFC 7519) con algoritmo HS256.
 *
 * Un JWT tiene 3 partes separadas por puntos:  CABECERA.CONTENIDO.FIRMA
 *   - CABECERA:  {"alg":"HS256","typ":"JWT"} en Base64URL
 *   - CONTENIDO: datos del usuario + expiración (exp) en Base64URL
 *   - FIRMA:     HMAC-SHA256(CABECERA + "." + CONTENIDO, clave secreta) en Base64URL
 */
@Component
public class JwtUtil {

    private final ObjectMapper json = new ObjectMapper();

    @Value("${jwt.secret}")
    private String secreto;

    @Value("${jwt.horas}")
    private int horas;

    public String crearToken(int id, String email, String nombre, String rol) {
        long ahora = System.currentTimeMillis() / 1000;   // en segundos

        Map<String, Object> cabecera = new LinkedHashMap<>();
        cabecera.put("alg", "HS256");
        cabecera.put("typ", "JWT");

        Map<String, Object> contenido = new LinkedHashMap<>();
        contenido.put("sub", id);
        contenido.put("email", email);
        contenido.put("nombre", nombre);
        contenido.put("rol", rol);
        contenido.put("iat", ahora);
        contenido.put("exp", ahora + horas * 3600L);

        try {
            String parte1 = base64Url(json.writeValueAsBytes(cabecera));
            String parte2 = base64Url(json.writeValueAsBytes(contenido));
            return parte1 + "." + parte2 + "." + firmar(parte1 + "." + parte2);
        } catch (Exception e) {
            throw new RuntimeException("No se pudo crear el token", e);
        }
    }

    /** Devuelve los datos del usuario si el token es válido, o null si no lo es. */
    public UsuarioToken validarToken(String token) {
        try {
            String[] partes = token.split("\\.");
            if (partes.length != 3) {
                return null;
            }

            // 1) La firma debe coincidir (si alguien cambió el contenido, no coincide)
            String firmaEsperada = firmar(partes[0] + "." + partes[1]);
            boolean firmaCorrecta = MessageDigest.isEqual(
                    firmaEsperada.getBytes(StandardCharsets.UTF_8),
                    partes[2].getBytes(StandardCharsets.UTF_8));
            if (!firmaCorrecta) {
                return null;
            }

            // 2) Leer el contenido y revisar que no haya expirado
            byte[] bytes = Base64.getUrlDecoder().decode(partes[1]);
            Map<?, ?> contenido = json.readValue(bytes, Map.class);

            long expira = ((Number) contenido.get("exp")).longValue();
            if (expira < System.currentTimeMillis() / 1000) {
                return null;
            }

            int id = ((Number) contenido.get("sub")).intValue();
            String email = (String) contenido.get("email");
            String nombre = (String) contenido.get("nombre");
            String rol = (String) contenido.get("rol");
            return new UsuarioToken(id, email, nombre, rol);
        } catch (Exception e) {
            return null;   // token mal formado
        }
    }

    private String firmar(String datos) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return base64Url(mac.doFinal(datos.getBytes(StandardCharsets.UTF_8)));
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
