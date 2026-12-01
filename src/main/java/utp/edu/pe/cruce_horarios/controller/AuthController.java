package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.Estudiante;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:8082"})
@Tag(name = "Autenticación Institucional", description = "Inicio de sesión unificado con detección automática de rol (Estudiante, Docente, Coordinador Académico)")
public class AuthController {

    private final DocenteRepository docenteRepository;
    private final EstudianteRepository estudianteRepository;
    private final CoordinadorRepository coordinadorRepository;
    private final String institutionalPassword;

    public AuthController(
            DocenteRepository docenteRepository,
            EstudianteRepository estudianteRepository,
            CoordinadorRepository coordinadorRepository,
            @Value("${app.auth.password:utp2026}") String institutionalPassword) {
        this.docenteRepository = docenteRepository;
        this.estudianteRepository = estudianteRepository;
        this.coordinadorRepository = coordinadorRepository;
        this.institutionalPassword = institutionalPassword;
    }

    public record LoginRequest(String rol, String codigo, String password) {}

    public record LoginResponse(String rol, String codigo, String nombres, String apellidos, String carrera) {}

    @Operation(summary = "POST /api/auth/login", description = "Valida código y contraseña institucional identificando automáticamente si corresponde a Estudiante, Docente o Coordinador Académico")
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        String codigo = req == null || req.codigo() == null ? "" : req.codigo().trim().toUpperCase();
        String password = req == null || req.password() == null ? "" : req.password();

        if (codigo.isBlank() || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", "Ingrese su código institucional y contraseña."));
        }

        if (!institutionalPassword.equals(password)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Contraseña institucional incorrecta."));
        }

        // 1. Verificar si es Coordinador Académico (COORD-01 .. COORD-31)
        Optional<Coordinador> coord = coordinadorRepository.findByCodigoIgnoreCase(codigo);
        if (coord.isPresent()) {
            Coordinador c = coord.get();
            return ResponseEntity.ok(new LoginResponse(
                    "Coordinador Académico", c.getCodigo(), c.getNombreCompleto(), "(" + c.getCarrera() + ")", c.getCarrera()));
        }

        // 2. Verificar si es Docente (DOC-101 .. DOC-450)
        Optional<Docente> docente = docenteRepository.findByCodigo(codigo);
        if (docente.isPresent()) {
            Docente d = docente.get();
            String rolFinal = codigo.startsWith("COORD") ? "Coordinador Académico" : "Docente";
            return ResponseEntity.ok(new LoginResponse(rolFinal, d.getCodigo(), d.getNombres(), d.getApellidos(), null));
        }

        // 3. Verificar si es Estudiante (U23231304 ..)
        Optional<Estudiante> estudiante = estudianteRepository.findByCodigo(codigo);
        if (estudiante.isPresent()) {
            Estudiante e = estudiante.get();
            return ResponseEntity.ok(new LoginResponse(
                    "Estudiante", e.getCodigo(), e.getNombres(), e.getApellidos(), e.getCarrera()));
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("mensaje", "El código institucional " + codigo + " no se encuentra registrado en el sistema."));
    }
}
