package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.dto.DocenteDTO;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/docentes")
@Tag(name = "Módulo de Docentes", description = "Endpoints para la gestión y consulta del personal docente")
public class DocenteController {

    private static final String[][] NOMBRES_CATALOGO = {
            {"Roberto", "Salazar Mendoza"},
            {"Patricia", "Gutiérrez Quispe"},
            {"Fernando", "Vásquez Huamán"},
            {"Lucía", "Chávez Paredes"},
            {"Miguel", "Torres Delgado"}
    };

    private static final String[] CURSOS_CATALOGO = {
            "Desarrollo Web Integrado",
            "Arquitectura de Software",
            "Base de Datos II",
            "Ingeniería de Software",
            "Redes y Comunicaciones"
    };

    private static final String[] AULAS_CATALOGO = {
            "A102", "AS101", "B205", "BS102", "C304", "CS101", "D201", "DS201",
            "E104", "F202", "G301", "H105", "HS201", "I204", "IS202"
    };

    private static final String[] DIAS_CATALOGO = {
            "Lunes", "Miercoles", "Viernes", "Martes", "Jueves"
    };

    @Autowired
    private DocenteRepository docenteRepository;

    @Autowired
    private HorarioPresencialRepository horarioPresencialRepository;

    @Operation(summary = "GET /api/docentes", description = "Lista completa de docentes registrados")
    @GetMapping
    public List<DocenteDTO> listar() {
        return docenteRepository.findAll().stream()
                .map(DocenteDTO::fromEntity)
                .toList();
    }

    @Operation(summary = "GET /api/docentes/{codigo}", description = "Búsqueda de docente por su código único")
    @GetMapping("/{codigo}")
    public ResponseEntity<DocenteDTO> buscarPorCodigo(@PathVariable String codigo) {
        return docenteRepository.findByCodigo(codigo.trim().toUpperCase())
                .map(DocenteDTO::fromEntity)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "POST /api/docentes", description = "Registra un docente o coordinador solo por código, autocompletando sus datos y horarios iniciales en horarios_presenciales")
    @PostMapping
    public DocenteDTO crear(@Valid @RequestBody DocenteDTO req) {
        String codigo = req.codigo().trim().toUpperCase();
        Optional<Docente> existente = docenteRepository.findByCodigo(codigo);
        if (existente.isPresent()) {
            return DocenteDTO.fromEntity(existente.get());
        }

        Docente docente = new Docente();
        docente.setCodigo(codigo);
        docente.setNombres(req.nombres());
        docente.setApellidos(req.apellidos());
        if (req.tipoContrato() != null) {
            docente.setTipoContrato(req.tipoContrato());
        }
        if (docente.getNombres() == null || docente.getNombres().isBlank()
                || docente.getApellidos() == null || docente.getApellidos().isBlank()) {
            if (codigo.startsWith("COORD")) {
                docente.setNombres("Alejandro");
                docente.setApellidos("Morales Vega (Coordinador)");
            } else {
                int idx = Math.abs(codigo.hashCode()) % NOMBRES_CATALOGO.length;
                if (docente.getNombres() == null || docente.getNombres().isBlank()) {
                    docente.setNombres(NOMBRES_CATALOGO[idx][0]);
                }
                if (docente.getApellidos() == null || docente.getApellidos().isBlank()) {
                    docente.setApellidos(NOMBRES_CATALOGO[idx][1]);
                }
            }
        }

        Docente guardado = docenteRepository.save(docente);

        if (!codigo.startsWith("COORD") && horarioPresencialRepository.findByCodDocenteIgnoreCase(codigo).isEmpty()) {
            int base = Math.abs(codigo.hashCode());
            String curso1 = CURSOS_CATALOGO[base % CURSOS_CATALOGO.length];
            String curso2 = CURSOS_CATALOGO[(base + 2) % CURSOS_CATALOGO.length];
            String aula1 = AULAS_CATALOGO[base % AULAS_CATALOGO.length];
            String aula2 = AULAS_CATALOGO[(base + 3) % AULAS_CATALOGO.length];

            horarioPresencialRepository.save(crearHorarioInicial(
                    guardado, "CUR-" + ((base % 900) + 100), curso1,
                    DIAS_CATALOGO[base % DIAS_CATALOGO.length],
                    LocalTime.of(8, 45), LocalTime.of(10, 15), aula1));
            horarioPresencialRepository.save(crearHorarioInicial(
                    guardado, "CUR-" + (((base + 2) % 900) + 100), curso2,
                    DIAS_CATALOGO[(base + 1) % DIAS_CATALOGO.length],
                    LocalTime.of(15, 45), LocalTime.of(17, 15), aula2));
        }

        return DocenteDTO.fromEntity(guardado);
    }

    private HorarioPresencial crearHorarioInicial(
            Docente docente, String codCurso, String curso, String dia,
            LocalTime inicio, LocalTime fin, String aula) {
        HorarioPresencial hp = new HorarioPresencial();
        hp.setCodDocente(docente.getCodigo());
        hp.setNomDocente(docente.getNombreCompleto());
        hp.setCodCurso(codCurso);
        hp.setCurso(curso);
        hp.setSeccion("1001");
        hp.setDiaClase(dia);
        hp.setHoraInicio(inicio);
        hp.setHoraFin(fin);
        hp.setHorasProg(BigDecimal.valueOf(2));
        hp.setClase(aula);
        hp.setModalidad(Modalidad.PRESENCIAL.name());
        hp.setTipoClase("Teoría Presencial");
        hp.setTipoSalon(TipoSalonClase.TEORIA.name());
        hp.setEsAulaVirtual(false);
        hp.setAforo(40);
        hp.setInscritos(25);
        return hp;
    }
}
