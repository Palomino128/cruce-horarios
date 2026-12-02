package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.dto.HorarioDTO;
import utp.edu.pe.cruce_horarios.model.dto.MatriculaDTO;
import utp.edu.pe.cruce_horarios.model.dto.ReprogramacionRequestDTO;
import utp.edu.pe.cruce_horarios.model.dto.ReprogramacionResponseDTO;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.service.CruceHorarioService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/horarios")
@Tag(name = "Módulo de Horarios y Reprogramaciones", description = "Endpoints para la consulta de horarios, disponibilidad presencial y validación de reprogramaciones")
public class HorarioController {

    private final CruceHorarioService cruceHorarioService;

    public HorarioController(CruceHorarioService cruceHorarioService) {
        this.cruceHorarioService = cruceHorarioService;
    }

    @Operation(summary = "GET /api/horarios/{codigo}", description = "Recupera la lista completa de horarios académicos regulares asignados a un docente desde horarios_presenciales (deduplicados)")
    @GetMapping("/{codigo}")
    public List<HorarioDTO> listarHorarios(@PathVariable String codigo) {
        return cruceHorarioService.obtenerCargaRegularDocente(codigo).stream()
                .map(hp -> HorarioDTO.fromPresencial(hp, cruceHorarioService.parsearDiaEspanol(hp.getDiaClase())))
                .toList();
    }

    @Operation(summary = "POST /api/horarios", description = "Valida reglas académicas (07:00-22:30, bloques de 45 min, traslado 15 min) e inserta un nuevo horario regular en horarios_presenciales")
    @PostMapping
    @PreAuthorize("hasRole('COORDINADOR')")
    public ResponseEntity<HorarioDTO> registrarHorario(@Valid @RequestBody HorarioDTO dto) {
        String diaEs = cruceHorarioService.diaEnEspanol(dto.getDia());
        HorarioPresencial guardado = cruceHorarioService.registrarHorarioRegular(dto.toPresencial(diaEs));
        return ResponseEntity.ok(HorarioDTO.fromPresencial(
                guardado, cruceHorarioService.parsearDiaEspanol(guardado.getDiaClase())));
    }

    @Operation(summary = "GET /api/horarios/estudiantes/{codigo}", description = "Recupera la lista de horarios académicos de un estudiante a partir de sus cursos matriculados en horarios_presenciales")
    @GetMapping("/estudiantes/{codigo}")
    public List<HorarioDTO> listarHorariosEstudiante(@PathVariable String codigo) {
        return cruceHorarioService.obtenerHorariosEstudiante(codigo).stream()
                .map(hp -> HorarioDTO.fromPresencial(hp, cruceHorarioService.parsearDiaEspanol(hp.getDiaClase())))
                .toList();
    }

    @Operation(summary = "POST /api/horarios/reprogramaciones", description = "Valida reglas académicas (07:00-22:30, hora académica 45 min, docente y salón), calcula el % de asistencia y persiste la reprogramación")
    @PostMapping(value = "/reprogramaciones")
    @PreAuthorize("hasAnyRole('DOCENTE', 'COORDINADOR')")
    public ResponseEntity<String> reprogramar(@Valid @RequestBody ReprogramacionRequestDTO req) {
        CruceHorarioService.ResultadoRegistroReprogramacion res =
                cruceHorarioService.registrarReprogramacion(req.toEntity());
        return res.ok()
                ? ResponseEntity.ok(res.mensaje())
                : ResponseEntity.badRequest().body(res.mensaje());
    }

    @Operation(summary = "GET /api/horarios/reprogramaciones", description = "Lista todas las reprogramaciones registradas")
    @GetMapping("/reprogramaciones")
    public List<ReprogramacionResponseDTO> listarTodasReprogramaciones() {
        return cruceHorarioService.listarTodasReprogramaciones().stream()
                .map(ReprogramacionResponseDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "PUT /api/horarios/reprogramaciones/{id}/confirmar", description = "Confirma una reprogramación solicitada cambiando su estado a CONFIRMADO")
    @PutMapping("/reprogramaciones/{id}/confirmar")
    @PreAuthorize("hasAnyRole('DOCENTE', 'COORDINADOR')")
    public ResponseEntity<ReprogramacionResponseDTO> confirmarReprogramacion(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String obs = body != null ? body.get("observacion") : null;
        Reprogramacion guardada = cruceHorarioService.confirmarReprogramacion(id, obs);
        return ResponseEntity.ok(ReprogramacionResponseDTO.fromEntity(guardada));
    }

    @Operation(summary = "PUT /api/horarios/reprogramaciones/{id}/rechazar", description = "Rechaza una solicitud de reprogramación registrando el motivo obligatorio del rechazo")
    @PutMapping("/reprogramaciones/{id}/rechazar")
    @PreAuthorize("hasAnyRole('DOCENTE', 'COORDINADOR')")
    public ResponseEntity<ReprogramacionResponseDTO> rechazarReprogramacion(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String obs = body != null
                ? (body.get("observacion") != null ? body.get("observacion") : body.get("motivoRechazo"))
                : null;
        Reprogramacion guardada = cruceHorarioService.rechazarReprogramacion(id, obs);
        return ResponseEntity.ok(ReprogramacionResponseDTO.fromEntity(guardada));
    }

    @Operation(summary = "DELETE /api/horarios/reprogramaciones/{id}", description = "Elimina una reprogramación por ID")
    @DeleteMapping("/reprogramaciones/{id}")
    @PreAuthorize("hasAnyRole('DOCENTE', 'COORDINADOR')")
    public ResponseEntity<Void> eliminarReprogramacion(@PathVariable Long id) {
        cruceHorarioService.eliminarReprogramacion(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "GET /api/horarios/matriculas", description = "Lista todas las matrículas registradas")
    @GetMapping("/matriculas")
    public List<MatriculaDTO> listarMatriculas() {
        return cruceHorarioService.listarMatriculas().stream()
                .map(MatriculaDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "POST /api/horarios/matriculas", description = "Registra la matrícula de un estudiante evitando duplicados en el mismo curso")
    @PostMapping("/matriculas")
    @PreAuthorize("hasRole('COORDINADOR')")
    public ResponseEntity<MatriculaDTO> registrarMatricula(@Valid @RequestBody MatriculaDTO matricula) {
        Matricula guardada = cruceHorarioService.registrarMatricula(matricula.estudianteCodigo(), matricula.curso());
        return ResponseEntity.ok(MatriculaDTO.fromEntity(guardada));
    }

    @Operation(summary = "GET /api/horarios/carga-docente/{codigo}", description = "Devuelve el régimen contractual (Tiempo Parcial/Completo), horas regulares por semana, horas de recuperación y margen disponible del docente")
    @GetMapping("/carga-docente/{codigo}")
    public ResponseEntity<CruceHorarioService.ResumenCargaDocente> obtenerCargaDocente(@PathVariable String codigo) {
        return ResponseEntity.ok(cruceHorarioService.calcularResumenCargaDocente(codigo));
    }

    @Operation(summary = "GET /api/horarios/reprogramaciones/asistencia-estimada", description = "Evalúa cuántos alumnos matriculados en un curso/sección pueden asistir sin cruce en una nueva fecha y franja")
    @GetMapping("/reprogramaciones/asistencia-estimada")
    public ResponseEntity<CruceHorarioService.DisponibilidadPresencial> calcularAsistenciaEstimada(
            @RequestParam(required = false, defaultValue = "") String codCurso,
            @RequestParam(required = false, defaultValue = "") String seccion,
            @RequestParam(required = false, defaultValue = "") String curso,
            @RequestParam String fecha,
            @RequestParam String horaInicio,
            @RequestParam String horaFin) {
        LocalDate f = LocalDate.parse(fecha.trim());
        LocalTime hi = LocalTime.parse(horaInicio.trim().length() == 5 ? horaInicio.trim() + ":00" : horaInicio.trim());
        LocalTime hf = LocalTime.parse(horaFin.trim().length() == 5 ? horaFin.trim() + ":00" : horaFin.trim());
        return ResponseEntity.ok(
                cruceHorarioService.calcularAsistenciaEstimada(codCurso, seccion, curso, f, hi, hf));
    }

    @Operation(summary = "POST /api/horarios/disponibilidad-presencial", description = "Calcula el porcentaje de estudiantes matriculados que pueden asistir presencialmente a la clase de recuperación")
    @PostMapping("/disponibilidad-presencial")
    public ResponseEntity<CruceHorarioService.DisponibilidadPresencial> calcularDisponibilidadPresencial(
            @Valid @RequestBody ReprogramacionRequestDTO req) {
        return ResponseEntity.ok(cruceHorarioService.calcularDisponibilidadPresencial(req.toEntity()));
    }

    @Operation(summary = "GET /api/horarios/recomendaciones", description = "Evalúa todas las opciones de fecha y hora de recuperación mostrando su porcentaje de asistencia y marcando como recomendadas las mayores al 50%")
    @GetMapping("/recomendaciones")
    public List<CruceHorarioService.OpcionRecuperacion> recomendarOpciones(
            @RequestParam String docenteCodigo,
            @RequestParam String curso,
            @RequestParam(required = false, defaultValue = "") String codCurso,
            @RequestParam(required = false, defaultValue = "") String seccion) {
        return cruceHorarioService.recomendarOpcionesRecuperacion(docenteCodigo, curso, codCurso, seccion);
    }

    @Operation(summary = "GET /api/horarios", description = "Lista todos los horarios regulares registrados en horarios_presenciales")
    @GetMapping
    public List<HorarioDTO> listarTodos() {
        return cruceHorarioService.listarTodosHorarios().stream()
                .map(hp -> HorarioDTO.fromPresencial(hp, cruceHorarioService.parsearDiaEspanol(hp.getDiaClase())))
                .toList();
    }

    @Operation(summary = "GET /api/horarios/reprogramaciones/{codigo}", description = "Lista las reprogramaciones asignadas a un docente")
    @GetMapping("/reprogramaciones/{codigo}")
    public List<ReprogramacionResponseDTO> listarReprogramacionesPorDocente(@PathVariable String codigo) {
        return cruceHorarioService.listarReprogramacionesPorDocente(codigo).stream()
                .map(ReprogramacionResponseDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "GET /api/horarios/reprogramaciones/estudiantes/{codigo}", description = "Lista las clases de recuperación de los cursos en los que el estudiante está matriculado")
    @GetMapping("/reprogramaciones/estudiantes/{codigo}")
    public List<ReprogramacionResponseDTO> listarReprogramacionesEstudiante(@PathVariable String codigo) {
        return cruceHorarioService.obtenerReprogramacionesEstudiante(codigo).stream()
                .map(ReprogramacionResponseDTO::fromEntity)
                .toList();
    }
}
