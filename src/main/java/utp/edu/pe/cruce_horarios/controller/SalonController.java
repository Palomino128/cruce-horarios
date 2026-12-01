package utp.edu.pe.cruce_horarios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import utp.edu.pe.cruce_horarios.model.dto.SalonDetalleDTO;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/salones")
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:8082"})
@Tag(name = "Módulo de Salones", description = "Consulta de salones limpios, entorno (Aula Virtual AV / Aula Física), modalidad, tipo Teoría/Práctica, inscritos y aforo")
public class SalonController {

    @Autowired
    private HorarioPresencialRepository horarioPresencialRepository;

    @Operation(summary = "GET /api/salones", description = "Devuelve los salones filtrables por entorno (TODOS/VIRTUAL/FISICO), modalidad (PRESENCIAL/REMOTO/SEMIPRESENCIAL) y tipo (TEORIA/PRACTICA)")
    @GetMapping
    public List<SalonDetalleDTO> listarSalones(
            @RequestParam(required = false, defaultValue = "") String modalidad,
            @RequestParam(required = false, defaultValue = "") String tipo,
            @RequestParam(required = false, defaultValue = "") String entorno) {

        String modFiltro = modalidad == null ? "" : modalidad.trim().toUpperCase();
        String tipoFiltro = tipo == null ? "" : tipo.trim().toUpperCase();
        String entornoFiltro = entorno == null ? "" : entorno.trim().toUpperCase();

        List<HorarioPresencial> todos = horarioPresencialRepository.findAll();

        Map<String, List<HorarioPresencial>> porAula = new LinkedHashMap<>();
        for (HorarioPresencial h : todos) {
            if (h.getClase() == null || h.getClase().isBlank()) {
                continue;
            }
            Modalidad m = Modalidad.fromTexto(h.getModalidad());
            TipoSalonClase t = TipoSalonClase.fromTipoClase(h.getTipoClase());
            boolean virtual = h.getEsAulaVirtual();

            if (!modFiltro.isEmpty() && !modFiltro.equals("TODAS") && !m.name().equals(modFiltro)) {
                continue;
            }
            if (!tipoFiltro.isEmpty() && !tipoFiltro.equals("TODOS") && !t.name().equals(tipoFiltro)) {
                continue;
            }
            if (!entornoFiltro.isEmpty() && !entornoFiltro.equals("TODOS")) {
                boolean pideVirtual = entornoFiltro.equals("VIRTUAL") || entornoFiltro.equals("AV") || entornoFiltro.equals("AULAS_VIRTUALES");
                boolean pideFisico = entornoFiltro.equals("FISICO") || entornoFiltro.equals("FISICA") || entornoFiltro.equals("SALONES_FISICOS");
                if (pideVirtual && !virtual) continue;
                if (pideFisico && virtual) continue;
            }
            String aula = h.getClase().trim().toUpperCase();
            porAula.computeIfAbsent(aula, k -> new java.util.ArrayList<>()).add(h);
        }

        return porAula.entrySet().stream()
                .map(entry -> construirDetalle(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(SalonDetalleDTO::codigoAula))
                .toList();
    }

    private SalonDetalleDTO construirDetalle(String codigoAula, List<HorarioPresencial> clases) {
        int maxAforo = 0;
        int maxInscritos = 0;
        long practicas = 0;
        boolean esVirtual = codigoAula.startsWith("AV") || "A0000".equals(codigoAula) || codigoAula.startsWith("TV");
        String ejemploTipo = esVirtual ? "Clase Virtual" : "Teoría Presencial";
        Modalidad modalidadPredominante = esVirtual ? Modalidad.REMOTO : Modalidad.PRESENCIAL;

        for (HorarioPresencial h : clases) {
            if (h.getAforo() != null && h.getAforo() > maxAforo) {
                maxAforo = h.getAforo();
            }
            if (h.getInscritos() != null && h.getInscritos() > maxInscritos) {
                maxInscritos = h.getInscritos();
            }
            if (TipoSalonClase.fromTipoClase(h.getTipoClase()) == TipoSalonClase.PRACTICA) {
                practicas++;
            }
            if (h.getTipoClase() != null && !h.getTipoClase().isBlank()) {
                ejemploTipo = h.getTipoClase();
            }
            if (h.getModalidad() != null && !h.getModalidad().isBlank()) {
                modalidadPredominante = Modalidad.fromTexto(h.getModalidad());
            }
        }

        TipoSalonClase tipoSalon = practicas * 2 >= clases.size() ? TipoSalonClase.PRACTICA : TipoSalonClase.TEORIA;
        int cuposDisponibles = Math.max(0, maxAforo - maxInscritos);
        double pctOcupacion = maxAforo > 0 ? Math.round((maxInscritos * 1000.0) / maxAforo) / 10.0 : 0.0;

        return new SalonDetalleDTO(
                codigoAula,
                tipoSalon.name(),
                ejemploTipo,
                modalidadPredominante.name(),
                modalidadPredominante.getEtiqueta(),
                esVirtual,
                esVirtual ? "Aula Virtual" : "Aula Física",
                maxInscritos,
                maxAforo,
                cuposDisponibles,
                pctOcupacion,
                clases.size()
        );
    }
}
