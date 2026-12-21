package cl.usach.tbd.alojamientos.controladores;

import cl.usach.tbd.alojamientos.entidades.PagoEntity;
import cl.usach.tbd.alojamientos.entidades.ResenaEntity;
import cl.usach.tbd.alojamientos.entidades.ReservaEntity;
import cl.usach.tbd.alojamientos.seguridad.UsuarioToken;
import cl.usach.tbd.alojamientos.servicios.ReservaServicio;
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
@RequestMapping("/api/reservas")
public class ReservaControlador {

    @Autowired
    private ReservaServicio reservaServicio;

    // Obtener reservas: huésped -> las suyas, anfitrión -> las de sus alojamientos, admin -> todas
    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION', 'ROLE_HUESPED')")
    public ResponseEntity<?> getReservas(@AuthenticationPrincipal UsuarioToken usuario) {
        try {
            List<Map<String, Object>> reservas = reservaServicio.listar(usuario);
            return ResponseEntity.ok(reservas);
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Crear una reserva (PENDIENTE). El trigger revisa las fechas y calcula el monto
    @PostMapping
    @PreAuthorize("hasAnyRole('ROLE_HUESPED')")
    public ResponseEntity<?> createReserva(@AuthenticationPrincipal UsuarioToken usuario,
                                           @RequestBody ReservaEntity reserva) {
        try {
            Map<String, Object> nueva = reservaServicio.crear(usuario, reserva);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SQLException e) {
            // Aquí llega el mensaje del trigger (fechas ocupadas, capacidad, etc.)
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Obtener una reserva por su id
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION', 'ROLE_HUESPED')")
    public ResponseEntity<?> getReservaById(@AuthenticationPrincipal UsuarioToken usuario,
                                            @PathVariable Integer id) {
        try {
            Map<String, Object> reserva = reservaServicio.detalle(usuario, id);
            return ResponseEntity.ok(reserva);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(UtilJdbc.mensajeError(e));
        }
    }

    // Cancelar una reserva
    @PutMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_ANFITRION', 'ROLE_HUESPED')")
    public ResponseEntity<?> cancelarReserva(@AuthenticationPrincipal UsuarioToken usuario,
                                             @PathVariable Integer id) {
        try {
            Map<String, Object> reserva = reservaServicio.cancelar(usuario, id);
            return ResponseEntity.ok(reserva);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Pagar una reserva (transacción: pago + confirmación)
    @PostMapping("/{id}/pagar")
    @PreAuthorize("hasAnyRole('ROLE_HUESPED')")
    public ResponseEntity<?> pagarReserva(@AuthenticationPrincipal UsuarioToken usuario,
                                          @PathVariable Integer id,
                                          @RequestBody PagoEntity pago) {
        try {
            Map<String, Object> respuesta = reservaServicio.pagar(usuario, id, pago);
            return ResponseEntity.ok(respuesta);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        } catch (SQLException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }

    // Reseñar una estadía terminada
    @PostMapping("/{id}/resena")
    @PreAuthorize("hasAnyRole('ROLE_HUESPED')")
    public ResponseEntity<?> createResena(@AuthenticationPrincipal UsuarioToken usuario,
                                          @PathVariable Integer id,
                                          @RequestBody ResenaEntity resena) {
        try {
            Map<String, Object> nueva = reservaServicio.resenar(usuario, id, resena);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (SQLException e) {
            // Aquí llega el mensaje del trigger trg_validar_resena
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(UtilJdbc.mensajeError(e));
        }
    }
}
