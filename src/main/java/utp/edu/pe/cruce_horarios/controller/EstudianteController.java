package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.dto.EstudianteDTO;
import utp.edu.pe.cruce_horarios.model.entity.Estudiante;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/estudiantes")
@Tag(name = "Módulo de Estudiantes", description = "Endpoints para la gestión y consulta de estudiantes")
public class EstudianteController {

    private static final String[][] ESTUDIANTES_CATALOGO = {
            { "Camila", "Flores Quispe" },
            { "Diego", "Valdivia Ramos" },
            { "Valeria", "Castro Medina" },
            { "Sebastián", "Paredes Huanca" },
            { "Sofía", "Ccahuana López" }
    };

    private static final String[] CURSOS_MATRICULA = {
            "Desarrollo Web Integrado",
            "Arquitectura de Software",
            "Base de Datos II",
            "Sistemas Operativos",
            "Inteligencia Artificial"
    };

    @Autowired
    private EstudianteRepository estudianteRepository;

    @Autowired
    private MatriculaRepository matriculaRepository;

    @Operation(summary = "GET /api/estudiantes", description = "Lista completa de estudiantes registrados")
    @GetMapping
    public List<EstudianteDTO> listar() {
        return estudianteRepository.findAll().stream()
                .map(EstudianteDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "GET /api/estudiantes/{codigo}", description = "Búsqueda de estudiante por su código único")
    @GetMapping("/{codigo}")
    public ResponseEntity<EstudianteDTO> buscarPorCodigo(@PathVariable String codigo) {
        return estudianteRepository.findByCodigo(codigo.trim().toUpperCase())
                .map(EstudianteDTO::fromEntity)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "POST /api/estudiantes", description = "Registra un estudiante solo por código, autocompletando sus datos y matrículas iniciales")
    @PostMapping
    public EstudianteDTO crear(@Valid @RequestBody EstudianteDTO req) {
        String codigo = req.codigo().trim().toUpperCase();
        Optional<Estudiante> existente = estudianteRepository.findByCodigo(codigo);
        if (existente.isPresent()) {
            return EstudianteDTO.fromEntity(existente.get());
        }

        Estudiante estudiante = new Estudiante();
        estudiante.setCodigo(codigo);
        estudiante.setNombres(req.nombres());
        estudiante.setApellidos(req.apellidos());
        estudiante.setCarrera(req.carrera());

        int idx = Math.abs(codigo.hashCode()) % ESTUDIANTES_CATALOGO.length;
        if (estudiante.getNombres() == null || estudiante.getNombres().isBlank()) {
            estudiante.setNombres(ESTUDIANTES_CATALOGO[idx][0]);
        }
        if (estudiante.getApellidos() == null || estudiante.getApellidos().isBlank()) {
            estudiante.setApellidos(ESTUDIANTES_CATALOGO[idx][1]);
        }

        Estudiante guardado = estudianteRepository.save(estudiante);

        if (matriculaRepository.findByEstudianteCodigo(codigo).isEmpty()) {
            String curso1 = CURSOS_MATRICULA[idx % CURSOS_MATRICULA.length];
            String curso2 = CURSOS_MATRICULA[(idx + 1) % CURSOS_MATRICULA.length];
            matriculaRepository.save(new Matricula(codigo, curso1));
            matriculaRepository.save(new Matricula(codigo, curso2));
        }

        return EstudianteDTO.fromEntity(guardado);
    }
}
