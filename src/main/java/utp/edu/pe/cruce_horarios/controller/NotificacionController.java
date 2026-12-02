package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import utp.edu.pe.cruce_horarios.model.entity.Notificacion;
import utp.edu.pe.cruce_horarios.service.NotificacionService;

import java.util.List;

@RestController
@RequestMapping("/api/notificaciones")
@Tag(name = "Notificaciones", description = "Notificaciones reactivas de solicitudes, aprobaciones y rechazos de reprogramación")
public class NotificacionController {

    private final NotificacionService notificacionService;

    public NotificacionController(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @Operation(summary = "GET /api/notificaciones/mias", description = "Lista las notificaciones más recientes del usuario autenticado")
    @GetMapping("/mias")
    public List<Notificacion> listarMias(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return List.of();
        }
        return notificacionService.listarParaUsuario(auth.getName(), extraerRol(auth));
    }

    @Operation(summary = "PUT /api/notificaciones/{id}/leer", description = "Marca una notificación como leída")
    @PutMapping("/{id}/leer")
    public ResponseEntity<Void> marcarLeida(@PathVariable Long id) {
        notificacionService.marcarLeida(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "PUT /api/notificaciones/leer-todas", description = "Marca todas las notificaciones del usuario autenticado como leídas")
    @PutMapping("/leer-todas")
    public ResponseEntity<Void> marcarTodasLeidas(Authentication auth) {
        if (auth != null && auth.getName() != null) {
            notificacionService.marcarTodasLeidas(auth.getName(), extraerRol(auth));
        }
        return ResponseEntity.noContent().build();
    }

    private String extraerRol(Authentication auth) {
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String a = ga.getAuthority();
            if ("ROLE_COORDINADOR".equalsIgnoreCase(a)) return "COORDINADOR";
            if ("ROLE_DOCENTE".equalsIgnoreCase(a)) return "DOCENTE";
            if ("ROLE_ESTUDIANTE".equalsIgnoreCase(a)) return "ESTUDIANTE";
        }
        return "ESTUDIANTE";
    }
}
