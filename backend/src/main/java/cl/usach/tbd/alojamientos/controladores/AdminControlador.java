package cl.usach.tbd.alojamientos.controladores;

import cl.usach.tbd.alojamientos.servicios.AdminServicio;
import cl.usach.tbd.alojamientos.util.UtilJdbc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

@RestController
@RequestMapping("/api/admin")
public class AdminControlador {

    @Autowired
    private AdminServicio adminServicio;

    // Refrescar la vista materializada mv_presion_turistica_barrio
    @PostMapping("/refrescar-vista")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN')")
    public ResponseEntity<?> refrescarVista() {
        try {
            Map<String, Object> respuesta = adminServicio.refrescarVista();
            return ResponseEntity.ok(respuesta);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Ejecutar el procedimiento almacenado para todos los alojamientos
    @PostMapping("/recalcular-distancias")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN')")
    public ResponseEntity<?> recalcularDistancias() {
        try {
            Map<String, Object> respuesta = adminServicio.recalcularDistancias();
            return ResponseEntity.ok(respuesta);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Marcar como completada las reservas confirmadas que ya terminaron
    @PostMapping("/completar-reservas")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN')")
    public ResponseEntity<?> completarReservas() {
        try {
            Map<String, Object> respuesta = adminServicio.completarReservas();
            return ResponseEntity.ok(respuesta);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }
}
