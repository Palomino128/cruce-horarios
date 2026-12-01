package utp.edu.pe.cruce_horarios.service;

import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.Horario;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class CruceHorarioService {

    private static final LocalTime HORA_INICIO_UNIV = LocalTime.of(7, 0);
    private static final LocalTime HORA_FIN_UNIV = LocalTime.of(22, 30);
    private static final LocalTime HORA_FIN_DOMINGO = LocalTime.of(14, 0);
    private static final int HORA_ACADEMICA_MIN = 45;
    private static final int INTERVALO_TRASLADO_MIN = 15;

    private static final Pattern PATTERN_TACNA_ARICA = Pattern.compile("^[AB](S1\\d{2}|[1-9]\\d{2})$");
    private static final Pattern PATTERN_PARRA_1 = Pattern.compile("^[C-G](S[12]\\d{2}|[1-9]\\d{2})$");
    private static final Pattern PATTERN_PARRA_2 = Pattern.compile("^[HI](S[12]\\d{2}|[1-9]\\d{2})$");
    private static final Pattern PATTERN_TACNA_SOTANO_EXCEDIDO = Pattern.compile("^[AB]S[2-9]\\d{2}$");
    private static final Pattern PATTERN_PARRA1_SOTANO_EXCEDIDO = Pattern.compile("^[C-G]S[3-9]\\d{2}$");
    private static final Pattern PATTERN_PARRA2_SOTANO_EXCEDIDO = Pattern.compile("^[HI]S[3-9]\\d{2}$");

    @Autowired
    private HorarioRepository horarioRepository;

    @Autowired
    private ReprogramacionRepository reprogramacionRepository;

    @Autowired
    private MatriculaRepository matriculaRepository;

    @Autowired(required = false)
    private HorarioPresencialRepository horarioPresencialRepository;

    @Autowired(required = false)
    private DocenteRepository docenteRepository;

    public CruceHorarioService() {}

    public CruceHorarioService(HorarioRepository horarioRepository, ReprogramacionRepository reprogramacionRepository) {
        this.horarioRepository = horarioRepository;
        this.reprogramacionRepository = reprogramacionRepository;
    }

    public CruceHorarioService(HorarioRepository horarioRepository,
                               ReprogramacionRepository reprogramacionRepository,
                               MatriculaRepository matriculaRepository) {
        this.horarioRepository = horarioRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.matriculaRepository = matriculaRepository;
    }

    private record Conflicto(String curso, String estudianteCodigo, String aulaOcupada) {}

    public record DisponibilidadPresencial(
            int totalEstudiantes,
            int disponibles,
            int conCruce,
            double porcentajeAsistencia,
            List<String> estudiantesConCruce
    ) {}

    public record OpcionRecuperacion(
            String fecha,
            String dia,
            String horaInicio,
            String horaFin,
            String aulaSugerida,
            double porcentajeAsistencia,
            boolean recomendada
    ) {}

    public record ResumenCargaDocente(
            String docenteCodigo,
            String tipoContrato,
            String tipoContratoEtiqueta,
            int horasMinimas,
            int horasMaximas,
            double horasRegularesSemana,
            double horasRecuperacion,
            double cargaTotal,
            double margenDisponible,
            boolean excedeLimite,
            boolean fueraDeRango,
            String alertaContrato
    ) {}

    private static final LocalDate INICIO_CICLO_UTP = LocalDate.of(2026, 8, 24);

    public int calcularSemanaAcademica(LocalDate fecha) {
        if (fecha == null) {
            return 1;
        }
        long dias = java.time.temporal.ChronoUnit.DAYS.between(INICIO_CICLO_UTP, fecha);
        int semana = (int) Math.floorDiv(dias, 7) + 1;
        return Math.max(1, Math.min(18, semana));
    }

    public Optional<String> validarLimiteHorasContrato(TipoContratoDocente contrato, double horasTotales) {
        TipoContratoDocente regimen = contrato != null ? contrato : TipoContratoDocente.TIEMPO_PARCIAL;
        double redondeadas = Math.round(horasTotales * 10.0) / 10.0;
        if (regimen == TipoContratoDocente.TIEMPO_PARCIAL && redondeadas > regimen.getHorasMaximas()) {
            return Optional.of("Límite contractual excedido (Tiempo Parcial): " + redondeadas
                    + " hrs supera el máximo permitido de " + regimen.getHorasMaximas() + " hrs semanales.");
        }
        if (regimen == TipoContratoDocente.TIEMPO_COMPLETO) {
            if (redondeadas > regimen.getHorasMaximas()) {
                return Optional.of("Límite contractual excedido (Tiempo Completo): " + redondeadas
                        + " hrs supera el máximo permitido de " + regimen.getHorasMaximas() + " hrs semanales.");
            }
            if (redondeadas < regimen.getHorasMinimas()) {
                return Optional.of("Carga fuera de rango contractual (Tiempo Completo): " + redondeadas
                        + " hrs está por debajo del mínimo de " + regimen.getHorasMinimas()
                        + " hrs (rango obligatorio: 33 a 38 hrs semanales).");
            }
        }
        return Optional.empty();
    }

    public ResumenCargaDocente calcularResumenCargaDocente(String docenteCodigo) {
        String doc = docenteCodigo == null ? "" : docenteCodigo.trim().toUpperCase();
        List<Horario> cargaRegular = obtenerCargaRegularDocente(doc);

        double horasReg = 0.0;
        for (Horario h : cargaRegular) {
            if (h.getHorasProg() != null && h.getHorasProg() > 0) {
                horasReg += h.getHorasProg();
            } else if (h.getHoraInicio() != null && h.getHoraFin() != null) {
                long min = Math.max(0, Duration.between(h.getHoraInicio(), h.getHoraFin()).toMinutes());
                horasReg += Math.round((min / 45.0) * 10.0) / 10.0;
            }
        }
        horasReg = Math.round(horasReg * 10.0) / 10.0;

        double horasRecup = 0.0;
        if (reprogramacionRepository != null && !doc.isBlank()) {
            List<Reprogramacion> reprogs = reprogramacionRepository.findByDocenteCodigo(doc);
            if (reprogs != null) {
                for (Reprogramacion r : reprogs) {
                    if ("RECHAZADO".equalsIgnoreCase(r.getEstado())) {
                        continue;
                    }
                    if (r.getHoraInicio() != null && r.getHoraFin() != null) {
                        long min = Math.max(0, Duration.between(r.getHoraInicio(), r.getHoraFin()).toMinutes());
                        horasRecup += Math.round((min / 45.0) * 10.0) / 10.0;
                    }
                }
            }
        }
        horasRecup = Math.round(horasRecup * 10.0) / 10.0;

        TipoContratoDocente contrato = TipoContratoDocente.fromHorasSemanales(horasReg);
        if (docenteRepository != null && !doc.isBlank()) {
            Optional<Docente> optDoc = docenteRepository.findByCodigo(doc);
            if (optDoc.isPresent() && optDoc.get().getTipoContrato() != null) {
                contrato = optDoc.get().getTipoContrato();
            }
        }

        double cargaTotal = Math.round((horasReg + horasRecup) * 10.0) / 10.0;
        double margen = Math.round((contrato.getHorasMaximas() - cargaTotal) * 10.0) / 10.0;
        Optional<String> alerta = validarLimiteHorasContrato(contrato, cargaTotal);
        boolean excede = cargaTotal > contrato.getHorasMaximas();
        boolean fueraDeRango = alerta.isPresent();

        return new ResumenCargaDocente(
                doc,
                contrato.name(),
                contrato.getEtiqueta(),
                contrato.getHorasMinimas(),
                contrato.getHorasMaximas(),
                horasReg,
                horasRecup,
                cargaTotal,
                margen,
                excede,
                fueraDeRango,
                alerta.orElse("")
        );
    }

    public DisponibilidadPresencial calcularAsistenciaEstimada(
            String codCurso, String seccion, String cursoFallback,
            LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        if (matriculaRepository == null || fecha == null || horaInicio == null || horaFin == null) {
            return new DisponibilidadPresencial(0, 0, 0, 100.0, List.of());
        }

        List<Matricula> mats = List.of();
        if (codCurso != null && !codCurso.isBlank() && seccion != null && !seccion.isBlank()) {
            mats = matriculaRepository.findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc(
                    codCurso.trim(), seccion.trim());
        }
        if ((mats == null || mats.isEmpty()) && cursoFallback != null && !cursoFallback.isBlank()) {
            mats = matriculaRepository.findByCurso(cursoFallback.trim());
        }
        if (mats == null || mats.isEmpty()) {
            return new DisponibilidadPresencial(0, 0, 0, 100.0, List.of());
        }

        DayOfWeek diaObjetivo = fecha.getDayOfWeek();
        String diaEs = diaEnEspanol(diaObjetivo);
        Set<String> estudiantesUnicos = new LinkedHashSet<>();
        for (Matricula m : mats) {
            if (m.getEstudianteCodigo() != null && !m.getEstudianteCodigo().isBlank()) {
                estudiantesUnicos.add(m.getEstudianteCodigo().trim().toUpperCase());
            }
        }

        // Mapear cursos ocupados en esa franja (desde horarios_presenciales + horarios)
        Set<String> codCursosConCruceEnFranja = new HashSet<>();
        Set<String> nombresCursosConCruceEnFranja = new HashSet<>();
        if (horarioPresencialRepository != null) {
            List<HorarioPresencial> delDia = horarioPresencialRepository.findByDiaClaseIgnoreCase(diaEs);
            for (HorarioPresencial hp : delDia) {
                if (seSolapan(hp.getHoraInicio(), hp.getHoraFin(), horaInicio, horaFin)) {
                    if (hp.getCodCurso() != null && !hp.getCodCurso().isBlank()) {
                        codCursosConCruceEnFranja.add(hp.getCodCurso().trim().toUpperCase());
                    }
                    if (hp.getCurso() != null && !hp.getCurso().isBlank()) {
                        nombresCursosConCruceEnFranja.add(hp.getCurso().trim().toUpperCase());
                    }
                }
            }
        }
        if (horarioRepository != null) {
            for (Horario h : horarioRepository.findAll()) {
                if (h.getDia() == diaObjetivo && seSolapan(h.getHoraInicio(), h.getHoraFin(), horaInicio, horaFin)) {
                    if (h.getCodCurso() != null && !h.getCodCurso().isBlank()) {
                        codCursosConCruceEnFranja.add(h.getCodCurso().trim().toUpperCase());
                    }
                    if (h.getCurso() != null && !h.getCurso().isBlank()) {
                        nombresCursosConCruceEnFranja.add(h.getCurso().trim().toUpperCase());
                    }
                }
            }
        }

        String codActual = codCurso == null ? "" : codCurso.trim().toUpperCase();
        String cursoActual = cursoFallback == null ? "" : cursoFallback.trim().toUpperCase();
        List<String> conCruce = new ArrayList<>();

        for (String estCod : estudiantesUnicos) {
            List<Matricula> matsEst = matriculaRepository.findByEstudianteCodigo(estCod);
            boolean tieneCruce = false;
            if (matsEst != null) {
                for (Matricula me : matsEst) {
                    String meCod = me.getCodCurso() == null ? "" : me.getCodCurso().trim().toUpperCase();
                    String meCur = me.getCurso() == null ? "" : me.getCurso().trim().toUpperCase();
                    if (!codActual.isBlank() && codActual.equals(meCod)) continue;
                    if (!cursoActual.isBlank() && cursoActual.equals(meCur)) continue;
                    if ((!meCod.isBlank() && codCursosConCruceEnFranja.contains(meCod))
                            || (!meCur.isBlank() && nombresCursosConCruceEnFranja.contains(meCur))) {
                        tieneCruce = true;
                        break;
                    }
                }
            }
            if (tieneCruce) {
                conCruce.add(estCod);
            }
        }

        int total = estudiantesUnicos.size();
        int disponibles = Math.max(0, total - conCruce.size());
        double porcentaje = total == 0 ? 100.0 : Math.round((disponibles * 1000.0) / total) / 10.0;
        return new DisponibilidadPresencial(total, disponibles, conCruce.size(), porcentaje, conCruce);
    }

    /**
     * Valida todas las reglas académicas universitarias para registrar una reprogramación:
     * 1) Rango universitario 07:00 am a 10:30 pm y hora fin > hora inicio.
     * 2) Duración múltiplo de la hora académica de 45 minutos.
     * 3) Docente sin cruce directo y con intervalo mínimo de 15 minutos de traslado.
     * 4) Salón libre (si fue especificado).
     * Los alumnos ya matriculados definen el porcentaje de asistencia (>50% recomendado).
     */
    public Optional<String> validarReglasAcademicas(Reprogramacion nueva) {
        if (nueva == null || nueva.getDocenteCodigo() == null || nueva.getDocenteCodigo().isBlank()
                || nueva.getCurso() == null || nueva.getCurso().isBlank()
                || nueva.getFecha() == null || nueva.getHoraInicio() == null || nueva.getHoraFin() == null) {
            return Optional.of("Complete docente, curso, fecha, hora de inicio y hora de fin.");
        }

        Optional<String> rangoError = validarFranjaHoraria(
                nueva.getFecha().getDayOfWeek(), nueva.getHoraInicio(), nueva.getHoraFin());
        if (rangoError.isPresent()) {
            return rangoError;
        }

        Modalidad modalidad = Modalidad.fromTexto(nueva.getModalidad());
        nueva.setModalidad(modalidad.name());
        if (nueva.getTipoClase() != null && !nueva.getTipoClase().isBlank()) {
            nueva.setTipoSalon(TipoSalonClase.fromTipoClase(nueva.getTipoClase()).name());
        }

        boolean esVirtual = nueva.getEsAulaVirtual()
                || esCodigoAulaVirtual(nueva.getAula())
                || modalidad == Modalidad.REMOTO;

        if (!esVirtual && nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaNorm = nueva.getAula().trim().toUpperCase();
            Optional<String> aulaError = validarFormatoAulaUtp(aulaNorm);
            if (aulaError.isPresent()) {
                return aulaError;
            }
            nueva.setAula(aulaNorm);
        } else if (esVirtual && nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaNorm = nueva.getAula().trim().toUpperCase();
            if (!esCodigoAulaVirtual(aulaNorm)) {
                return Optional.of("Esta sesión corresponde a una Clase Virtual: debe asignar un aula virtual (código AV...).");
            }
            nueva.setAula(aulaNorm);
        }

        String doc = nueva.getDocenteCodigo().trim().toUpperCase();
        nueva.setDocenteCodigo(doc);

        if (horarioRepository != null) {
            List<Horario> horariosDoc = horarioRepository.findByDocenteCodigo(doc);
            Optional<String> cruceHorario = buscarCruceEnHorarios(horariosDoc, nueva);
            if (cruceHorario.isPresent()) {
                return Optional.of("No se puede reprogramar: el docente tiene cruce de horario con " + cruceHorario.get());
            }
        }

        if (reprogramacionRepository != null) {
            List<Reprogramacion> reprogsDoc = reprogramacionRepository.findByDocenteCodigo(doc);
            Optional<String> cruceReprog = buscarCruceEnReprogramaciones(reprogsDoc, nueva);
            if (cruceReprog.isPresent()) {
                return Optional.of("No se puede reprogramar: el docente ya tiene otra recuperación en " + cruceReprog.get());
            }
        }

        if (esVirtual) {
            nueva.setEsAulaVirtual(true);
            if (nueva.getAula() == null || nueva.getAula().isBlank()) {
                nueva.setAula("AV001");
            }
            return Optional.empty();
        }

        if (nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaSolicitada = nueva.getAula().trim().toUpperCase();
            if (horarioRepository != null) {
                List<Horario> mismosSalones = horarioRepository.findAll().stream()
                        .filter(h -> h.getAula() != null && aulaSolicitada.equalsIgnoreCase(h.getAula().trim()))
                        .toList();
                Optional<String> cruceSalonHorario = buscarCruceEnHorarios(mismosSalones, nueva);
                if (cruceSalonHorario.isPresent()) {
                    return Optional.of("No se puede reprogramar: el salón " + aulaSolicitada
                            + " está ocupado por el curso " + cruceSalonHorario.get());
                }
            }
            if (reprogramacionRepository != null) {
                List<Reprogramacion> mismasReprogs = reprogramacionRepository.findAll().stream()
                        .filter(r -> !"RECHAZADO".equalsIgnoreCase(r.getEstado()))
                        .filter(r -> r.getAula() != null && aulaSolicitada.equalsIgnoreCase(r.getAula().trim()))
                        .toList();
                Optional<String> cruceSalonReprog = buscarCruceEnReprogramaciones(mismasReprogs, nueva);
                if (cruceSalonReprog.isPresent()) {
                    return Optional.of("No se puede reprogramar: el salón " + aulaSolicitada
                            + " está ocupado por la recuperación de " + cruceSalonReprog.get());
                }
            }
            if (horarioPresencialRepository != null) {
                String diaEs = diaEnEspanol(nueva.getFecha().getDayOfWeek());
                List<HorarioPresencial> ocupacionesPresenciales = horarioPresencialRepository
                        .findByClaseIgnoreCaseAndDiaClaseIgnoreCase(aulaSolicitada, diaEs);
                for (HorarioPresencial hp : ocupacionesPresenciales) {
                    if (seSolapan(hp.getHoraInicio(), hp.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                        return Optional.of("No se puede reprogramar: el salón " + aulaSolicitada
                                + " está ocupado en la base presencial el " + diaEs + " por "
                                + hp.getCurso() + " (Sec. " + hp.getSeccion() + ").");
                    }
                }
            }

            Integer aforoSalon = obtenerAforoDeAula(aulaSolicitada);
            if (aforoSalon == null) {
                aforoSalon = nueva.getAforoSalon();
            }
            int totalInscritos = 0;
            if (nueva.getCantidadAlumnos() != null && nueva.getCantidadAlumnos() > 0) {
                totalInscritos = nueva.getCantidadAlumnos();
            } else if (matriculaRepository != null) {
                List<Matricula> inscritosCurso = matriculaRepository.findByCurso(nueva.getCurso());
                totalInscritos = inscritosCurso == null ? 0 : (int) inscritosCurso.stream()
                        .map(Matricula::getEstudianteCodigo)
                        .filter(c -> c != null && !c.isBlank())
                        .distinct()
                        .count();
            }
            if (aforoSalon != null && totalInscritos > aforoSalon) {
                return Optional.of("Capacidad excedida en el salón " + aulaSolicitada + ": "
                        + totalInscritos + " alumnos inscritos superan el aforo máximo de " + aforoSalon + ".");
            }

            if (horarioPresencialRepository != null && nueva.getTipoSalon() != null && !nueva.getTipoSalon().isBlank()) {
                List<String> tiposAula = horarioPresencialRepository.obtenerTiposDeSalonPorAula(aulaSolicitada);
                if (tiposAula != null && !tiposAula.isEmpty()) {
                    String tipoRequerido = nueva.getTipoSalon().trim().toUpperCase();
                    boolean compatible = tiposAula.stream().anyMatch(t -> tipoRequerido.equalsIgnoreCase(t));
                    if (!compatible) {
                        String tipoAulaEtiqueta = tiposAula.contains("PRACTICA") ? "Práctica" : "Teoría";
                        String tipoReqEtiqueta = "PRACTICA".equals(tipoRequerido) ? "Clase Práctica" : "Clase Teórica";
                        return Optional.of("El salón " + aulaSolicitada + " es de tipo " + tipoAulaEtiqueta
                                + " y no corresponde a una " + tipoReqEtiqueta + ".");
                    }
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Devuelve la carga horaria regular unificada de un docente combinando
     * la base presencial completa (10,227 registros) y los horarios base.
     */
    public List<Horario> obtenerCargaRegularDocente(String docenteCodigo) {
        if (docenteCodigo == null || docenteCodigo.isBlank()) {
            return List.of();
        }
        String doc = docenteCodigo.trim().toUpperCase();
        List<Horario> resultado = new ArrayList<>();
        Set<String> firmas = new HashSet<>();

        if (horarioPresencialRepository != null) {
            List<HorarioPresencial> presenciales = horarioPresencialRepository.findByCodDocenteIgnoreCase(doc);
            for (HorarioPresencial hp : presenciales) {
                Horario h = mapearPresencialAHorario(hp);
                if (h != null) {
                    String key = (h.getCurso() + "|" + h.getSeccion() + "|" + h.getDia() + "|" + h.getHoraInicio()).toUpperCase();
                    if (firmas.add(key)) {
                        resultado.add(h);
                    }
                }
            }
        }

        if (horarioRepository != null) {
            List<Horario> base = horarioRepository.findByDocenteCodigo(doc);
            for (Horario h : base) {
                String key = (h.getCurso() + "|" + (h.getSeccion() == null ? "" : h.getSeccion()) + "|" + h.getDia() + "|" + h.getHoraInicio()).toUpperCase();
                if (firmas.add(key)) {
                    resultado.add(h);
                }
            }
        }

        resultado.sort(Comparator
                .comparing((Horario h) -> h.getDia() != null ? h.getDia().getValue() : 9)
                .thenComparing(h -> h.getHoraInicio() != null ? h.getHoraInicio() : LocalTime.MIN));
        return resultado;
    }

    /**
     * Busca la sesión regular original del docente (por horarioOrigenId o por docenteCodigo + curso + seccion),
     * valida que el curso pertenezca a su carga regular y autocompleta codCurso, curso, seccion,
     * tipoClase, tipoSalon (TEORIA/PRACTICA), modalidad e inscritos.
     */
    public Optional<String> autocompletarYValidarOrigenDocente(Reprogramacion nueva) {
        if (nueva == null || nueva.getDocenteCodigo() == null || nueva.getDocenteCodigo().isBlank()) {
            return Optional.of("El código del docente es obligatorio.");
        }
        String doc = nueva.getDocenteCodigo().trim().toUpperCase();
        nueva.setDocenteCodigo(doc);

        List<Horario> cargaDocente = obtenerCargaRegularDocente(doc);
        if (cargaDocente.isEmpty()) {
            return Optional.empty();
        }

        Horario origen = null;
        if (nueva.getHorarioOrigenId() != null) {
            Long origenId = nueva.getHorarioOrigenId();
            origen = cargaDocente.stream()
                    .filter(h -> origenId.equals(h.getId()))
                    .findFirst()
                    .orElse(null);
        }

        if (origen == null && nueva.getCurso() != null && !nueva.getCurso().isBlank()) {
            String cursoReq = nueva.getCurso().trim();
            String secReq = nueva.getSeccion() != null ? nueva.getSeccion().trim() : "";
            String tipoReq = nueva.getTipoSalon() != null ? nueva.getTipoSalon().trim() : "";

            origen = cargaDocente.stream()
                    .filter(h -> cursoReq.equalsIgnoreCase(h.getCurso()))
                    .filter(h -> secReq.isBlank() || secReq.equalsIgnoreCase(h.getSeccion()))
                    .filter(h -> tipoReq.isBlank() || tipoReq.equalsIgnoreCase(h.getTipoSalon()))
                    .findFirst()
                    .orElseGet(() -> cargaDocente.stream()
                            .filter(h -> cursoReq.equalsIgnoreCase(h.getCurso()))
                            .findFirst()
                            .orElse(null));
        }

        if (origen == null) {
            String cursoMostrar = nueva.getCurso() != null && !nueva.getCurso().isBlank()
                    ? nueva.getCurso().trim()
                    : "(sin curso)";
            return Optional.of("El docente " + doc + " no tiene asignado el curso " + cursoMostrar + " en su carga regular.");
        }

        nueva.setHorarioOrigenId(origen.getId());
        if (origen.getCodCurso() != null && !origen.getCodCurso().isBlank()) {
            nueva.setCodCurso(origen.getCodCurso());
        }
        nueva.setCurso(origen.getCurso());
        if (origen.getSeccion() != null && !origen.getSeccion().isBlank()) {
            nueva.setSeccion(origen.getSeccion());
        }
        if (origen.getTipoClase() != null && !origen.getTipoClase().isBlank()) {
            nueva.setTipoClase(origen.getTipoClase());
        }
        nueva.setTipoSalon(origen.getTipoSalon());
        if (origen.getModalidad() != null && !origen.getModalidad().isBlank()) {
            nueva.setModalidad(Modalidad.fromTexto(origen.getModalidad()).name());
        }
        boolean origenVirtual = esCodigoAulaVirtual(origen.getAula())
                || Modalidad.fromTexto(origen.getModalidad()) == Modalidad.REMOTO;
        nueva.setEsAulaVirtual(origenVirtual);
        if (origenVirtual && (nueva.getAula() == null || nueva.getAula().isBlank())) {
            nueva.setAula(esCodigoAulaVirtual(origen.getAula()) ? origen.getAula().trim().toUpperCase() : "AV001");
        }
        if (origen.getInscritos() != null && origen.getInscritos() > 0) {
            nueva.setCantidadAlumnos(origen.getInscritos());
        }
        return Optional.empty();
    }

    public boolean esCodigoAulaVirtual(String aula) {
        if (aula == null || aula.isBlank()) {
            return false;
        }
        String u = aula.trim().toUpperCase();
        return u.startsWith("AV") || "A0000".equals(u) || u.startsWith("TV")
                || "REMOTO".equals(u) || "VIRTUAL".equals(u);
    }

    private Horario mapearPresencialAHorario(HorarioPresencial hp) {
        if (hp == null || hp.getCurso() == null || hp.getCurso().isBlank()) {
            return null;
        }
        DayOfWeek dia = parsearDiaEspanol(hp.getDiaClase());
        if (dia == null || hp.getHoraInicio() == null || hp.getHoraFin() == null) {
            return null;
        }
        Horario h = new Horario();
        h.setId(hp.getId());
        h.setDocenteCodigo(hp.getCodDocente());
        h.setCodCurso(hp.getCodCurso());
        h.setCurso(hp.getCurso());
        h.setSeccion(hp.getSeccion());
        h.setCarrera(hp.getCarrera());
        h.setCoordinadorCodigo(hp.getCoordinadorCodigo());
        h.setCoordinadorNombre(hp.getCoordinadorCurso());
        h.setDia(dia);
        h.setHoraInicio(hp.getHoraInicio());
        h.setHoraFin(hp.getHoraFin());
        h.setHorasProg(hp.getHorasProg() != null ? hp.getHorasProg().intValue() : null);
        h.setAula(hp.getClase());
        h.setModalidad(Modalidad.fromTexto(hp.getModalidad()).name());
        h.setTipoClase(hp.getTipoClase());
        h.setTipoSalon(hp.getTipoSalon());
        h.setInscritos(hp.getInscritos());
        h.setAforo(hp.getAforo());
        return h;
    }

    private DayOfWeek parsearDiaEspanol(String diaTexto) {
        if (diaTexto == null || diaTexto.isBlank()) {
            return null;
        }
        String norm = diaTexto.trim().toUpperCase()
                .replace("Á", "A").replace("É", "E").replace("Í", "I").replace("Ó", "O").replace("Ú", "U");
        return switch (norm) {
            case "LUNES", "MONDAY" -> DayOfWeek.MONDAY;
            case "MARTES", "TUESDAY" -> DayOfWeek.TUESDAY;
            case "MIERCOLES", "WEDNESDAY" -> DayOfWeek.WEDNESDAY;
            case "JUEVES", "THURSDAY" -> DayOfWeek.THURSDAY;
            case "VIERNES", "FRIDAY" -> DayOfWeek.FRIDAY;
            case "SABADO", "SATURDAY" -> DayOfWeek.SATURDAY;
            case "DOMINGO", "SUNDAY" -> DayOfWeek.SUNDAY;
            default -> null;
        };
    }

    public Integer obtenerAforoDeAula(String aula) {
        if (aula == null || aula.isBlank() || horarioPresencialRepository == null) {
            return null;
        }
        return horarioPresencialRepository.obtenerAforoMaximoDeAula(aula.trim().toUpperCase());
    }

    private String diaEnEspanol(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miercoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sabado";
            case SUNDAY -> "Domingo";
        };
    }

    public Optional<String> validarHorarioRegular(Horario h) {
        if (h == null || h.getDocenteCodigo() == null || h.getDocenteCodigo().isBlank()
                || h.getCurso() == null || h.getCurso().isBlank()
                || h.getDia() == null || h.getHoraInicio() == null || h.getHoraFin() == null) {
            return Optional.of("Todos los campos del horario regular son obligatorios.");
        }

        Optional<String> rangoError = validarFranjaHoraria(h.getDia(), h.getHoraInicio(), h.getHoraFin());
        if (rangoError.isPresent()) {
            return rangoError;
        }

        if (h.getAula() != null && !h.getAula().isBlank()) {
            String aulaNorm = h.getAula().trim().toUpperCase();
            Optional<String> aulaError = validarFormatoAulaUtp(aulaNorm);
            if (aulaError.isPresent()) {
                return aulaError;
            }
            h.setAula(aulaNorm);
        }

        String doc = h.getDocenteCodigo().trim().toUpperCase();
        h.setDocenteCodigo(doc);

        if (horarioRepository != null) {
            List<Horario> horariosDoc = horarioRepository.findByDocenteCodigo(doc);
            for (Horario ex : horariosDoc) {
                if (ex.getDia() == h.getDia()) {
                    if (seSolapan(ex.getHoraInicio(), ex.getHoraFin(), h.getHoraInicio(), h.getHoraFin())) {
                        return Optional.of("El docente " + doc + " ya tiene clase (" + ex.getCurso() + ") en esa franja.");
                    }
                    long gap = calcularIntervaloMinutos(ex.getHoraInicio(), ex.getHoraFin(), h.getHoraInicio(), h.getHoraFin());
                    if (gap < INTERVALO_TRASLADO_MIN) {
                        return Optional.of("Intervalo de traslado insuficiente (" + gap
                                + " min): se requieren al menos 15 minutos con " + ex.getCurso() + ".");
                    }
                }
            }
            if (h.getAula() != null && !h.getAula().isBlank()) {
                String aula = h.getAula().trim().toUpperCase();
                for (Horario ex : horarioRepository.findAll()) {
                    if (ex.getDia() == h.getDia() && ex.getAula() != null && aula.equalsIgnoreCase(ex.getAula().trim())
                            && seSolapan(ex.getHoraInicio(), ex.getHoraFin(), h.getHoraInicio(), h.getHoraFin())) {
                        return Optional.of("El salón " + aula + " ya está ocupado por " + ex.getCurso() + ".");
                    }
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> validarFranjaHoraria(DayOfWeek dia, LocalTime hi, LocalTime hf) {
        if (!hf.isAfter(hi)) {
            return Optional.of("La hora de fin debe ser posterior a la hora de inicio.");
        }
        if (dia == DayOfWeek.SUNDAY) {
            if (hi.isBefore(HORA_INICIO_UNIV) || hf.isAfter(HORA_FIN_DOMINGO)) {
                return Optional.of("Los domingos el horario universitario permitido es de 07:00 am a 02:00 pm (14:00).");
            }
        } else if (hi.isBefore(HORA_INICIO_UNIV) || hf.isAfter(HORA_FIN_UNIV)) {
            return Optional.of("El horario universitario permitido de lunes a sábado es de 07:00 am a 10:30 pm (22:30).");
        }
        long minutos = Duration.between(hi, hf).toMinutes();
        if (minutos < HORA_ACADEMICA_MIN || minutos % HORA_ACADEMICA_MIN != 0) {
            return Optional.of("La duración de clase debe ser múltiplo de la hora académica de 45 minutos (45, 90, 135 min...). Actual: "
                    + minutos + " min.");
        }
        return Optional.empty();
    }

    public Optional<String> validarFormatoAulaUtp(String aula) {
        if (aula == null || aula.isBlank()) {
            return Optional.empty();
        }
        String clean = aula.trim().toUpperCase();
        if (horarioPresencialRepository != null && !horarioPresencialRepository.findByClaseIgnoreCase(clean).isEmpty()) {
            return Optional.empty();
        }
        char pab = clean.charAt(0);
        if (pab == 'A' || pab == 'B') {
            if (PATTERN_TACNA_ARICA.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_TACNA_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Tacna y Arica (pabellones A y B) las aulas subterráneas solo llegan al piso -1 (ej. AS101, BS102).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Tacna y Arica: use A/B + piso (ej. A101) o S1xx para sótano -1 (ej. AS101).");
        }
        if (pab >= 'C' && pab <= 'G') {
            if (PATTERN_PARRA_1.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_PARRA1_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Parra 1 (pabellones C–G) las aulas subterráneas solo llegan hasta el piso -2 (ej. CS101, DS201).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Parra 1: use C–G + piso (ej. C302) o S1xx/S2xx para sótano -1/-2 (ej. DS201).");
        }
        if (pab == 'H' || pab == 'I') {
            if (PATTERN_PARRA_2.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_PARRA2_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Parra 2 (pabellones H–I) las aulas subterráneas solo llegan hasta el piso -2 (ej. HS101, IS202).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Parra 2: use H–I + piso (ej. H203) o S1xx/S2xx para sótano -1/-2 (ej. HS201).");
        }
        return Optional.of("Pabellón no válido (" + clean
                + "). Las 3 sedes UTP son: Sede Tacna y Arica (A–B, sótano -1: AS101), Sede Parra 1 (C–G, sótano -1/-2: CS101, DS201) y Sede Parra 2 (H–I, sótano -1/-2: HS101, IS202).");
    }

    public String obtenerSedeDeAula(String aula) {
        if (aula == null || aula.isBlank()) {
            return "Sede UTP";
        }
        char pab = aula.trim().toUpperCase().charAt(0);
        if (pab == 'A' || pab == 'B') {
            return "Sede Tacna y Arica";
        }
        if (pab >= 'C' && pab <= 'G') {
            return "Sede Parra 1";
        }
        if (pab == 'H' || pab == 'I') {
            return "Sede Parra 2";
        }
        return "Sede UTP";
    }

    public boolean existeCruce(Reprogramacion nueva) {
        return detectarConflicto(nueva).isPresent();
    }

    public Optional<String> obtenerCursoEnConflicto(Reprogramacion nueva) {
        return detectarConflicto(nueva).map(Conflicto::curso);
    }

    public Optional<String> obtenerMensajeConflicto(Reprogramacion nueva) {
        return detectarConflicto(nueva).map(c -> {
            if (c.aulaOcupada() != null) {
                return "No se puede reprogramar: el salón " + c.aulaOcupada()
                        + " está ocupado por el curso " + c.curso();
            }
            if (c.estudianteCodigo() == null) {
                return "No se puede reprogramar: existe un cruce de horario con " + c.curso();
            }
            return "No se puede reprogramar: existe un cruce de horario del estudiante "
                    + c.estudianteCodigo() + " con el curso " + c.curso();
        });
    }

    public List<Reprogramacion> obtenerReprogramacionesEstudiante(String estudianteCodigo) {
        List<Reprogramacion> resultado = new ArrayList<>();
        if (matriculaRepository == null || reprogramacionRepository == null || estudianteCodigo == null) {
            return resultado;
        }
        List<Matricula> matriculas = matriculaRepository.findByEstudianteCodigo(estudianteCodigo.trim().toUpperCase());
        if (matriculas == null || matriculas.isEmpty()) {
            matriculas = matriculaRepository.findByEstudianteCodigo(estudianteCodigo);
        }
        if (matriculas == null) {
            return resultado;
        }
        Set<Long> idsVistos = new HashSet<>();
        for (Matricula m : matriculas) {
            if (m.getCurso() == null) {
                continue;
            }
            List<Reprogramacion> reprogsCurso = reprogramacionRepository.findByCurso(m.getCurso());
            if (reprogsCurso != null) {
                for (Reprogramacion r : reprogsCurso) {
                    if ("RECHAZADO".equalsIgnoreCase(r.getEstado())) {
                        continue;
                    }
                    if (r.getId() == null || idsVistos.add(r.getId())) {
                        resultado.add(r);
                    }
                }
            }
        }
        return resultado;
    }

    public List<Horario> obtenerHorariosEstudiante(String estudianteCodigo) {
        List<Horario> resultado = new ArrayList<>();
        if (matriculaRepository == null || horarioRepository == null || estudianteCodigo == null) {
            return resultado;
        }
        List<Matricula> matriculas = matriculaRepository.findByEstudianteCodigo(estudianteCodigo);
        if (matriculas == null) {
            return resultado;
        }
        for (Matricula m : matriculas) {
            if (m.getCurso() == null) {
                continue;
            }
            List<Horario> horariosCurso = horarioRepository.findByCurso(m.getCurso());
            if (horariosCurso != null) {
                resultado.addAll(horariosCurso);
            }
        }
        return resultado;
    }

    public DisponibilidadPresencial calcularDisponibilidadPresencial(Reprogramacion nueva) {
        if (matriculaRepository == null || nueva == null || nueva.getCurso() == null
                || nueva.getFecha() == null || nueva.getHoraInicio() == null || nueva.getHoraFin() == null) {
            return new DisponibilidadPresencial(0, 0, 0, 100.0, List.of());
        }

        List<Matricula> inscritos = matriculaRepository.findByCurso(nueva.getCurso());
        if (inscritos == null || inscritos.isEmpty()) {
            return new DisponibilidadPresencial(0, 0, 0, 100.0, List.of());
        }

        Set<String> codigosUnicos = new LinkedHashSet<>();
        for (Matricula m : inscritos) {
            if (m.getEstudianteCodigo() != null && !m.getEstudianteCodigo().isBlank()) {
                codigosUnicos.add(m.getEstudianteCodigo());
            }
        }

        List<String> afectados = new ArrayList<>();
        for (String estCodigo : codigosUnicos) {
            if (estudianteTieneCruce(estCodigo, nueva)) {
                afectados.add(estCodigo);
            }
        }

        int total = codigosUnicos.size();
        int conCruce = afectados.size();
        int disponibles = Math.max(0, total - conCruce);
        double porcentaje = total == 0 ? 100.0 : Math.round((disponibles * 1000.0) / total) / 10.0;

        return new DisponibilidadPresencial(total, disponibles, conCruce, porcentaje, afectados);
    }

    public List<OpcionRecuperacion> recomendarOpcionesRecuperacion(String docenteCodigo, String curso) {
        if (docenteCodigo == null || docenteCodigo.isBlank() || curso == null || curso.isBlank()) {
            return List.of();
        }
        String doc = docenteCodigo.trim().toUpperCase();
        String cur = curso.trim();

        List<Horario> horariosDocente = horarioRepository != null ? horarioRepository.findByDocenteCodigo(doc) : List.of();
        List<Reprogramacion> reprogsDocente = reprogramacionRepository != null ? reprogramacionRepository.findByDocenteCodigo(doc) : List.of();
        List<Horario> todosHorarios = horarioRepository != null ? horarioRepository.findAll() : List.of();
        List<Reprogramacion> todasReprogs = reprogramacionRepository != null ? reprogramacionRepository.findAll() : List.of();

        List<String> salonesBase = List.of(
                "A101", "AS101", "A205", "B108", "BS102", "B204",
                "C302", "CS101", "D105", "DS201", "E201", "F305",
                "G102", "H203", "HS101", "HS201", "I301", "IS202"
        );
        LocalTime[][] franjas = new LocalTime[][]{
                {LocalTime.of(7, 0), LocalTime.of(8, 30)},
                {LocalTime.of(8, 45), LocalTime.of(10, 15)},
                {LocalTime.of(10, 30), LocalTime.of(12, 0)},
                {LocalTime.of(12, 15), LocalTime.of(13, 45)},
                {LocalTime.of(14, 0), LocalTime.of(15, 30)},
                {LocalTime.of(15, 45), LocalTime.of(17, 15)},
                {LocalTime.of(17, 30), LocalTime.of(19, 0)},
                {LocalTime.of(19, 15), LocalTime.of(20, 45)},
                {LocalTime.of(21, 0), LocalTime.of(22, 30)}
        };

        List<OpcionRecuperacion> opciones = new ArrayList<>();
        LocalDate hoy = LocalDate.now();

        for (int offset = 1; offset <= 7; offset++) {
            LocalDate fecha = hoy.plusDays(offset);
            DayOfWeek dia = fecha.getDayOfWeek();

            for (LocalTime[] franja : franjas) {
                LocalTime hi = franja[0];
                LocalTime hf = franja[1];
                if (dia == DayOfWeek.SUNDAY && hf.isAfter(HORA_FIN_DOMINGO)) {
                    continue;
                }

                Reprogramacion candidata = new Reprogramacion();
                candidata.setDocenteCodigo(doc);
                candidata.setCurso(cur);
                candidata.setFecha(fecha);
                candidata.setHoraInicio(hi);
                candidata.setHoraFin(hf);

                // Omitir solo si el docente tiene cruce directo
                if (buscarCruceEnHorarios(horariosDocente, candidata).isPresent()
                        || buscarCruceEnReprogramaciones(reprogsDocente, candidata).isPresent()) {
                    continue;
                }

                String aulaLibre = salonesBase.stream()
                        .filter(aula -> salonLibre(aula, dia, fecha, hi, hf, todosHorarios, todasReprogs))
                        .findFirst()
                        .orElse("A101");

                DisponibilidadPresencial disp = calcularDisponibilidadPresencial(candidata);
                double porcentaje = disp.porcentajeAsistencia();
                boolean recomendada = porcentaje > 50.0;

                opciones.add(new OpcionRecuperacion(
                        fecha.toString(),
                        dia.name(),
                        hi.toString(),
                        hf.toString(),
                        aulaLibre,
                        porcentaje,
                        recomendada
                ));
            }
        }

        opciones.sort(Comparator
                .comparingDouble(OpcionRecuperacion::porcentajeAsistencia).reversed()
                .thenComparing(OpcionRecuperacion::fecha)
                .thenComparing(OpcionRecuperacion::horaInicio));
        return opciones;
    }

    private boolean salonLibre(String aula, DayOfWeek dia, LocalDate fecha, LocalTime hi, LocalTime hf,
                               List<Horario> todosHorarios, List<Reprogramacion> todasReprogs) {
        for (Horario h : todosHorarios) {
            if (h.getDia() == dia && h.getAula() != null && aula.equalsIgnoreCase(h.getAula().trim())
                    && seSolapan(h.getHoraInicio(), h.getHoraFin(), hi, hf)) {
                return false;
            }
        }
        for (Reprogramacion r : todasReprogs) {
            if (!"RECHAZADO".equalsIgnoreCase(r.getEstado())
                    && fecha.equals(r.getFecha()) && r.getAula() != null && aula.equalsIgnoreCase(r.getAula().trim())
                    && seSolapan(r.getHoraInicio(), r.getHoraFin(), hi, hf)) {
                return false;
            }
        }
        return true;
    }

    private boolean estudianteTieneCruce(String estudianteCodigo, Reprogramacion nueva) {
        List<Matricula> cursosEstudiante = matriculaRepository.findByEstudianteCodigo(estudianteCodigo);
        if (cursosEstudiante == null) {
            return false;
        }
        for (Matricula m : cursosEstudiante) {
            if (m.getCurso() == null) {
                continue;
            }
            if (horarioRepository != null && buscarCruceEnHorarios(
                    horarioRepository.findByCurso(m.getCurso()), nueva).isPresent()) {
                return true;
            }
            if (reprogramacionRepository != null && buscarCruceEnReprogramaciones(
                    reprogramacionRepository.findByCurso(m.getCurso()), nueva).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private Optional<Conflicto> detectarConflicto(Reprogramacion nueva) {
        if (nueva == null || nueva.getDocenteCodigo() == null || nueva.getFecha() == null
                || nueva.getHoraInicio() == null || nueva.getHoraFin() == null) {
            return Optional.empty();
        }

        // 1. Validar contra el horario regular del docente
        if (horarioRepository != null) {
            Optional<String> cruceHorario = buscarCruceEnHorarios(
                    horarioRepository.findByDocenteCodigo(nueva.getDocenteCodigo()), nueva);
            if (cruceHorario.isPresent()) {
                return Optional.of(new Conflicto(cruceHorario.get(), null, null));
            }
        }

        // 2. Validar contra reprogramaciones previas del mismo docente
        if (reprogramacionRepository != null) {
            Optional<String> cruceReprog = buscarCruceEnReprogramaciones(
                    reprogramacionRepository.findByDocenteCodigo(nueva.getDocenteCodigo()), nueva);
            if (cruceReprog.isPresent()) {
                return Optional.of(new Conflicto(cruceReprog.get(), null, null));
            }
        }

        // 3. Si el docente está libre, validar contra los horarios y reprogramaciones de los estudiantes matriculados
        if (matriculaRepository != null && nueva.getCurso() != null) {
            List<Matricula> inscritos = matriculaRepository.findByCurso(nueva.getCurso());
            if (inscritos != null) {
                for (Matricula inscrito : inscritos) {
                    String estudianteCodigo = inscrito.getEstudianteCodigo();
                    if (estudianteCodigo == null) {
                        continue;
                    }
                    List<Matricula> cursosEstudiante = matriculaRepository.findByEstudianteCodigo(estudianteCodigo);
                    if (cursosEstudiante == null) {
                        continue;
                    }
                    for (Matricula m : cursosEstudiante) {
                        if (m.getCurso() == null) {
                            continue;
                        }
                        if (horarioRepository != null) {
                            Optional<String> cruceEstHorario = buscarCruceEnHorarios(
                                    horarioRepository.findByCurso(m.getCurso()), nueva);
                            if (cruceEstHorario.isPresent()) {
                                return Optional.of(new Conflicto(cruceEstHorario.get(), estudianteCodigo, null));
                            }
                        }
                        if (reprogramacionRepository != null) {
                            Optional<String> cruceEstReprog = buscarCruceEnReprogramaciones(
                                    reprogramacionRepository.findByCurso(m.getCurso()), nueva);
                            if (cruceEstReprog.isPresent()) {
                                return Optional.of(new Conflicto(cruceEstReprog.get(), estudianteCodigo, null));
                            }
                        }
                    }
                }
            }
        }

        // 4. Validar disponibilidad física del salón si se indicó un aula explícita
        if (nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaSolicitada = nueva.getAula().trim().toUpperCase();
            if (horarioRepository != null) {
                List<Horario> mismosSalones = horarioRepository.findAll().stream()
                        .filter(h -> h.getAula() != null && aulaSolicitada.equalsIgnoreCase(h.getAula().trim()))
                        .toList();
                Optional<String> cruceSalonHorario = buscarCruceEnHorarios(mismosSalones, nueva);
                if (cruceSalonHorario.isPresent()) {
                    return Optional.of(new Conflicto(cruceSalonHorario.get(), null, aulaSolicitada));
                }
            }
            if (reprogramacionRepository != null) {
                List<Reprogramacion> mismasReprogs = reprogramacionRepository.findAll().stream()
                        .filter(r -> !"RECHAZADO".equalsIgnoreCase(r.getEstado()))
                        .filter(r -> r.getAula() != null && aulaSolicitada.equalsIgnoreCase(r.getAula().trim()))
                        .toList();
                Optional<String> cruceSalonReprog = buscarCruceEnReprogramaciones(mismasReprogs, nueva);
                if (cruceSalonReprog.isPresent()) {
                    return Optional.of(new Conflicto(cruceSalonReprog.get(), null, aulaSolicitada));
                }
            }
        }

        return Optional.empty();
    }

    private Optional<String> buscarCruceEnHorarios(List<Horario> horarios, Reprogramacion nueva) {
        if (horarios == null) {
            return Optional.empty();
        }
        DayOfWeek diaDeLaFecha = nueva.getFecha().getDayOfWeek();
        for (Horario h : horarios) {
            if (h.getDia() != null && h.getDia() == diaDeLaFecha) {
                if (seSolapan(h.getHoraInicio(), h.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                    return Optional.ofNullable(h.getCurso());
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> buscarCruceEnReprogramaciones(List<Reprogramacion> previas, Reprogramacion nueva) {
        if (previas == null) {
            return Optional.empty();
        }
        for (Reprogramacion r : previas) {
            if ("RECHAZADO".equalsIgnoreCase(r.getEstado())) {
                continue;
            }
            if (nueva.getId() != null && nueva.getId().equals(r.getId())) {
                continue;
            }
            if (nueva.getFecha().equals(r.getFecha())) {
                if (seSolapan(r.getHoraInicio(), r.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                    return Optional.ofNullable(r.getCurso());
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> buscarViolacionTrasladoEnHorarios(List<Horario> horarios, Reprogramacion nueva) {
        if (horarios == null) {
            return Optional.empty();
        }
        DayOfWeek diaDeLaFecha = nueva.getFecha().getDayOfWeek();
        for (Horario h : horarios) {
            if (h.getDia() != null && h.getDia() == diaDeLaFecha
                    && !seSolapan(h.getHoraInicio(), h.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                long gap = calcularIntervaloMinutos(h.getHoraInicio(), h.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin());
                if (gap < INTERVALO_TRASLADO_MIN) {
                    return Optional.of("Intervalo de traslado docente insuficiente (" + gap
                            + " min): se requieren al menos 15 minutos con " + h.getCurso()
                            + " (" + h.getHoraInicio() + "–" + h.getHoraFin() + ").");
                }
            }
        }
        return Optional.empty();
    }

    private Optional<String> buscarViolacionTrasladoEnReprogramaciones(List<Reprogramacion> previas, Reprogramacion nueva) {
        if (previas == null) {
            return Optional.empty();
        }
        for (Reprogramacion r : previas) {
            if ("RECHAZADO".equalsIgnoreCase(r.getEstado())) {
                continue;
            }
            if (nueva.getId() != null && nueva.getId().equals(r.getId())) {
                continue;
            }
            if (nueva.getFecha().equals(r.getFecha())
                    && !seSolapan(r.getHoraInicio(), r.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                long gap = calcularIntervaloMinutos(r.getHoraInicio(), r.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin());
                if (gap < INTERVALO_TRASLADO_MIN) {
                    return Optional.of("Intervalo de traslado docente insuficiente (" + gap
                            + " min): se requieren al menos 15 minutos con la recuperación de " + r.getCurso() + ".");
                }
            }
        }
        return Optional.empty();
    }

    private long calcularIntervaloMinutos(LocalTime ini1, LocalTime fin1, LocalTime ini2, LocalTime fin2) {
        if (ini1 == null || fin1 == null || ini2 == null || fin2 == null) {
            return Long.MAX_VALUE;
        }
        if (!ini2.isBefore(fin1)) {
            return Duration.between(fin1, ini2).toMinutes();
        }
        if (!ini1.isBefore(fin2)) {
            return Duration.between(fin2, ini1).toMinutes();
        }
        return 0;
    }

    public boolean seSolapan(LocalTime inicio1, LocalTime fin1, LocalTime inicio2, LocalTime fin2) {
        if (inicio1 == null || fin1 == null || inicio2 == null || fin2 == null) {
            return false;
        }
        return inicio1.isBefore(fin2) && inicio2.isBefore(fin1);
    }
}
