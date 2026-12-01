package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/matriculas")
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:8082"})
@Tag(name = "Módulo de Matrículas por Clase", description = "Consulta de la lista completa de alumnos inscritos (con nombres completos únicos) por curso y sección")
public class MatriculaController {

    @Autowired
    private MatriculaRepository matriculaRepository;

    @Autowired
    private HorarioPresencialRepository horarioPresencialRepository;

    @Autowired
    private CoordinadorRepository coordinadorRepository;

    @Operation(summary = "GET /api/matriculas/curso/{codCurso}/seccion/{seccion}", description = "Devuelve los alumnos inscritos (código y nombre completo único) de un curso y sección junto al docente y coordinador de carrera")
    @GetMapping("/curso/{codCurso}/seccion/{seccion}")
    public ResponseEntity<Map<String, Object>> listarPorCursoYSeccion(
            @PathVariable String codCurso,
            @PathVariable String seccion) {
        List<Matricula> mats = matriculaRepository
                .findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc(
                        codCurso.trim(), seccion.trim());

        HorarioPresencial ref = horarioPresencialRepository.findByCodCurso(codCurso.trim()).stream()
                .filter(h -> seccion.trim().equalsIgnoreCase(h.getSeccion()))
                .findFirst()
                .orElse(null);

        return ResponseEntity.ok(construirRespuesta(codCurso.trim(), seccion.trim(), ref, mats));
    }

    @Operation(summary = "GET /api/matriculas/horario/{horarioId}", description = "Devuelve la lista completa de alumnos inscritos para un registro de HorarioPresencial por ID")
    @GetMapping("/horario/{horarioId}")
    public ResponseEntity<Map<String, Object>> listarPorHorarioId(@PathVariable Long horarioId) {
        Optional<HorarioPresencial> opt = horarioPresencialRepository.findById(horarioId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        HorarioPresencial ref = opt.get();
        List<Matricula> mats = matriculaRepository
                .findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc(
                        ref.getCodCurso(), ref.getSeccion() == null ? "" : ref.getSeccion());
        return ResponseEntity.ok(construirRespuesta(ref.getCodCurso(), ref.getSeccion(), ref, mats));
    }

    private Map<String, Object> construirRespuesta(
            String codCurso, String seccion, HorarioPresencial ref, List<Matricula> mats) {
        String carrera = ref != null ? ref.getCarrera() : (mats.isEmpty() ? "" : mats.get(0).getCarrera());
        Coordinador coord = carrera != null && !carrera.isBlank()
                ? coordinadorRepository.findByCarreraIgnoreCase(carrera).orElse(null)
                : null;

        List<Map<String, Object>> alumnos = new ArrayList<>(mats.size());
        int num = 1;
        for (Matricula m : mats) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("numero", num++);
            item.put("codigo", m.getEstudianteCodigo());
            item.put("nombreCompleto", m.getEstudianteNombreCompleto() != null
                    ? m.getEstudianteNombreCompleto()
                    : m.getEstudianteCodigo());
            alumnos.add(item);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("codCurso", codCurso);
        res.put("curso", ref != null ? ref.getCurso() : (mats.isEmpty() ? "" : mats.get(0).getCurso()));
        res.put("seccion", seccion);
        res.put("carrera", carrera);
        res.put("clase", ref != null ? ref.getClase() : null);
        res.put("modalidad", ref != null ? ref.getModalidad() : null);
        res.put("tipoClase", ref != null ? ref.getTipoClase() : null);
        res.put("tipoSalon", ref != null ? ref.getTipoSalon() : null);
        res.put("aforo", ref != null ? ref.getAforo() : null);
        res.put("inscritos", alumnos.size());
        res.put("docenteCodigo", ref != null ? ref.getCodDocente() : null);
        res.put("docenteNombre", ref != null ? ref.getNomDocente() : null);
        res.put("coordinadorCodigo", coord != null ? coord.getCodigo() : (ref != null ? ref.getCoordinadorCodigo() : null));
        res.put("coordinadorNombre", coord != null ? coord.getNombreCompleto() : (ref != null ? ref.getCoordinadorCurso() : null));
        res.put("coordinadorCorreo", coord != null ? coord.getCorreo() : null);
        res.put("alumnos", alumnos);
        return res;
    }
}
