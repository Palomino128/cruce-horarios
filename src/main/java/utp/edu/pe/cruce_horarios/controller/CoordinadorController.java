package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.dto.CoordinadorDTO;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coordinadores")
@Tag(name = "Módulo de Coordinadores por Carrera", description = "Gestión de los 31 coordinadores académicos (1 por carrera) y auditoría de integridad")
public class CoordinadorController {

    @Autowired
    private CoordinadorRepository coordinadorRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Operation(summary = "GET /api/coordinadores", description = "Lista los 31 coordinadores académicos ordenados por código (1 por carrera)")
    @GetMapping
    public List<CoordinadorDTO> listar() {
        return coordinadorRepository.findAllByOrderByCodigoAsc().stream()
                .map(CoordinadorDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "GET /api/coordinadores/carrera/{carrera}", description = "Obtiene el coordinador asignado a una carrera específica")
    @GetMapping("/carrera/{carrera}")
    public ResponseEntity<CoordinadorDTO> buscarPorCarrera(@PathVariable String carrera) {
        return coordinadorRepository.findByCarreraIgnoreCase(carrera.trim())
                .map(CoordinadorDTO::fromEntity)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "GET /api/coordinadores/auditoria", description = "Verifica en vivo las 4 invariantes SQL del modelo académico")
    @GetMapping("/auditoria")
    public Map<String, Object> auditoriaIntegridad() {
        Long coordTotal = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM coordinadores", Long.class);
        Long coordCarreras = jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT carrera) FROM coordinadores", Long.class);
        Long docTotal = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM docentes", Long.class);
        Long estTotal = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM estudiantes", Long.class);
        Long estNombresUnicos = jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT nombre_completo) FROM estudiantes", Long.class);
        Long hpTotal = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM horarios_presenciales", Long.class);
        Long matTotal = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM matriculas", Long.class);
        Long dupMat = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT estudiante_codigo, cod_curso
                    FROM matriculas
                    GROUP BY estudiante_codigo, cod_curso
                    HAVING COUNT(*) > 1
                ) t
                """, Long.class);
        Long crucesDoc = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM horarios_presenciales a
                JOIN horarios_presenciales b
                  ON a.id < b.id
                 AND a.cod_docente = b.cod_docente
                 AND a.dia_clase = b.dia_clase
                 AND (a.cod_curso <> b.cod_curso OR a.seccion <> b.seccion)
                 AND a.hora_inicio < b.hora_fin
                 AND b.hora_inicio < a.hora_fin
                """, Long.class);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("coordinadoresTotal", coordTotal);
        res.put("coordinadoresCarrerasDistintas", coordCarreras);
        res.put("docentesTotal", docTotal);
        res.put("estudiantesTotal", estTotal);
        res.put("estudiantesNombresUnicos", estNombresUnicos);
        res.put("horariosPresencialesTotal", hpTotal);
        res.put("matriculasTotal", matTotal);
        res.put("duplicadosMatriculaEstudianteCurso", dupMat);
        res.put("crucesDocenteHorarioRegular", crucesDoc);
        return res;
    }
}
