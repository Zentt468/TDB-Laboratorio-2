package cl.usach.tbd.alojamientos.controladores;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class InicioControlador {

    // Comprobar que la API está funcionando
    @GetMapping("/api")
    public ResponseEntity<?> inicio() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("api", "Plataforma de Arriendo de Alojamientos Turísticos - Grupo 4");
        respuesta.put("estado", "funcionando");
        return ResponseEntity.ok(respuesta);
    }
}
