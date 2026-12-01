package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import utp.edu.pe.cruce_horarios.exception.RecursoNoEncontradoException;
import utp.edu.pe.cruce_horarios.exception.ReglaNegocioException;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.Estudiante;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;
import utp.edu.pe.cruce_horarios.security.JwtService;

import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación Institucional", description = "Inicio de sesión unificado con BCrypt y emisión de token JWT con detección automática de rol")
public class AuthController {

    private final DocenteRepository docenteRepository;
    private final EstudianteRepository estudianteRepository;
    private final CoordinadorRepository coordinadorRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(
            DocenteRepository docenteRepository,
            EstudianteRepository estudianteRepository,
            CoordinadorRepository coordinadorRepository,
            JwtService jwtService,
            PasswordEncoder passwordEncoder) {
        this.docenteRepository = docenteRepository;
        this.estudianteRepository = estudianteRepository;
        this.coordinadorRepository = coordinadorRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    public record LoginRequest(String codigo, String password) {}

    public record LoginResponse(
            String rol,
            String codigo,
            String nombres,
            String apellidos,
            String carrera,
            String token
    ) {}

    @Operation(summary = "POST /api/auth/login", description = "Valida código y contraseña contra password_hash (BCrypt) emitiendo un JWT firmado con el rol detectado (ESTUDIANTE, DOCENTE o COORDINADOR)")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest req) {
        String codigo = req == null || req.codigo() == null ? "" : req.codigo().trim().toUpperCase();
        String password = req == null || req.password() == null ? "" : req.password();

        if (codigo.isBlank() || password.isBlank()) {
            throw new ReglaNegocioException("Ingrese su código institucional y contraseña.");
        }

        Optional<Coordinador> coord = coordinadorRepository.findByCodigoIgnoreCase(codigo);
        if (coord.isPresent()) {
            Coordinador c = coord.get();
            if (!validarPassword(password, c.getPasswordHash())) {
                throw new BadCredentialsException("Credenciales institucionales incorrectas.");
            }
            String token = jwtService.generarToken(c.getCodigo(), "COORDINADOR");
            return ResponseEntity.ok(new LoginResponse(
                    "Coordinador Académico", c.getCodigo(), c.getNombreCompleto(), "(" + c.getCarrera() + ")", c.getCarrera(), token));
        }

        Optional<Docente> docente = docenteRepository.findByCodigo(codigo);
        if (docente.isPresent()) {
            Docente d = docente.get();
            if (!validarPassword(password, d.getPasswordHash())) {
                throw new BadCredentialsException("Credenciales institucionales incorrectas.");
            }
            String token = jwtService.generarToken(d.getCodigo(), "DOCENTE");
            return ResponseEntity.ok(new LoginResponse(
                    "Docente", d.getCodigo(), d.getNombres(), d.getApellidos(), null, token));
        }

        Optional<Estudiante> estudiante = estudianteRepository.findByCodigo(codigo);
        if (estudiante.isPresent()) {
            Estudiante e = estudiante.get();
            if (!validarPassword(password, e.getPasswordHash())) {
                throw new BadCredentialsException("Credenciales institucionales incorrectas.");
            }
            String token = jwtService.generarToken(e.getCodigo(), "ESTUDIANTE");
            return ResponseEntity.ok(new LoginResponse(
                    "Estudiante", e.getCodigo(), e.getNombres(), e.getApellidos(), e.getCarrera(), token));
        }

        throw new RecursoNoEncontradoException(
                "El código institucional " + codigo + " no se encuentra registrado en el sistema.");
    }

    private boolean validarPassword(String rawPassword, String passwordHash) {
        return passwordHash != null && !passwordHash.isBlank() && passwordEncoder.matches(rawPassword, passwordHash);
    }
}
