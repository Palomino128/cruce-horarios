package utp.edu.pe.cruce_horarios.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Detecta solapamientos horarios de docente, estudiantes matriculados y aulas
 * (incluyendo buffer de traslado entre sedes distintas en Arequipa).
 * Utiliza únicamente consultas filtradas por código, día y fecha (sin findAll en memoria).
 */
@Service
public class ValidadorCruceService {

    private static final LocalTime HORA_INICIO_UNIV = LocalTime.of(7, 0);
    private static final LocalTime HORA_FIN_UNIV = LocalTime.of(22, 30);
    private static final LocalTime HORA_FIN_DOMINGO = LocalTime.of(14, 0);
    private static final int HORA_ACADEMICA_MIN = 45;
    private static final int INTERVALO_TRASLADO_MIN = 15;

    public record Conflicto(String curso, String estudianteCodigo, String aulaOcupada) {}

    private final HorarioPresencialRepository horarioPresencialRepository;
    private final ReprogramacionRepository reprogramacionRepository;
    private final MatriculaRepository matriculaRepository;
    private final SedeAulaResolver sedeAulaResolver;

    @Autowired
    public ValidadorCruceService(
            HorarioPresencialRepository horarioPresencialRepository,
            ReprogramacionRepository reprogramacionRepository,
            MatriculaRepository matriculaRepository,
            SedeAulaResolver sedeAulaResolver) {
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.matriculaRepository = matriculaRepository;
        this.sedeAulaResolver = sedeAulaResolver != null ? sedeAulaResolver : new SedeAulaResolver(horarioPresencialRepository);
    }

    public Optional<String> validarFranjaHoraria(DayOfWeek dia, LocalTime hi, LocalTime hf) {
        if (dia == null || hi == null || hf == null) {
            return Optional.of("Día, hora de inicio y hora de fin son obligatorios.");
        }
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
                || sedeAulaResolver.esAulaVirtual(nueva.getAula())
                || modalidad == Modalidad.REMOTO;

        if (!esVirtual && nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaNorm = sedeAulaResolver.normalizarAula(nueva.getAula());
            Optional<String> aulaError = sedeAulaResolver.validarFormatoAulaUtp(aulaNorm);
            if (aulaError.isPresent()) {
                return aulaError;
            }
            nueva.setAula(aulaNorm);
        } else if (esVirtual && nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaNorm = sedeAulaResolver.normalizarAula(nueva.getAula());
            if (!sedeAulaResolver.esAulaVirtual(aulaNorm)) {
                return Optional.of("Esta sesión corresponde a una Clase Virtual: debe asignar un aula virtual (código AV...).");
            }
            nueva.setAula(aulaNorm);
        }

        String doc = nueva.getDocenteCodigo().trim().toUpperCase();
        nueva.setDocenteCodigo(doc);

        if (horarioPresencialRepository != null) {
            List<HorarioPresencial> horariosDoc = horarioPresencialRepository.findByCodDocenteIgnoreCase(doc);
            Optional<String> cruceHorario = buscarCruceEnHorariosPresenciales(horariosDoc, nueva);
            if (cruceHorario.isPresent()) {
                return Optional.of("No se puede reprogramar: el docente tiene cruce de horario con " + cruceHorario.get());
            }
            Optional<String> bufferError = validarBufferTrasladoInterSede(horariosDoc, nueva);
            if (bufferError.isPresent()) {
                return bufferError;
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
            String aulaSolicitada = sedeAulaResolver.normalizarAula(nueva.getAula());
            if (reprogramacionRepository != null) {
                List<Reprogramacion> mismasReprogs = reprogramacionRepository
                        .findByAulaIgnoreCaseAndFecha(aulaSolicitada, nueva.getFecha());
                Optional<String> cruceSalonReprog = buscarCruceEnReprogramaciones(mismasReprogs, nueva);
                if (cruceSalonReprog.isPresent()) {
                    return Optional.of("No se puede reprogramar: el salón " + aulaSolicitada
                            + " está ocupado por la recuperación de " + cruceSalonReprog.get());
                }
            }
            if (horarioPresencialRepository != null) {
                String diaEs = sedeAulaResolver.diaEnEspanol(nueva.getFecha().getDayOfWeek());
                List<HorarioPresencial> ocupacionesPresenciales = horarioPresencialRepository
                        .findByClaseIgnoreCaseAndDiaClaseIgnoreCase(aulaSolicitada, diaEs);
                if (ocupacionesPresenciales != null) {
                    for (HorarioPresencial hp : ocupacionesPresenciales) {
                        if (seSolapan(hp.getHoraInicio(), hp.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                            return Optional.of("No se puede reprogramar: el salón " + aulaSolicitada
                                    + " está ocupado en la base presencial el " + diaEs + " por "
                                    + hp.getCurso() + " (Sec. " + hp.getSeccion() + ").");
                        }
                    }
                }
            }

            Integer aforoSalon = obtenerAforoDeAula(aulaSolicitada);
            if (aforoSalon == null || aforoSalon <= 0) {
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

    public Optional<String> validarHorarioRegular(HorarioPresencial h) {
        DayOfWeek dia = h == null ? null : sedeAulaResolver.parsearDiaEspanol(h.getDiaClase());
        if (h == null || h.getCodDocente() == null || h.getCodDocente().isBlank()
                || h.getCurso() == null || h.getCurso().isBlank()
                || dia == null || h.getHoraInicio() == null || h.getHoraFin() == null) {
            return Optional.of("Todos los campos del horario regular son obligatorios.");
        }

        Optional<String> rangoError = validarFranjaHoraria(dia, h.getHoraInicio(), h.getHoraFin());
        if (rangoError.isPresent()) {
            return rangoError;
        }

        if (h.getClase() != null && !h.getClase().isBlank()) {
            String aulaNorm = sedeAulaResolver.normalizarAula(h.getClase());
            if (!sedeAulaResolver.esAulaVirtual(aulaNorm)) {
                Optional<String> aulaError = sedeAulaResolver.validarFormatoAulaUtp(aulaNorm);
                if (aulaError.isPresent()) {
                    return aulaError;
                }
            }
            h.setClase(aulaNorm);
            h.setEsAulaVirtual(aulaNorm != null && aulaNorm.startsWith("AV"));
        }

        String doc = h.getCodDocente().trim().toUpperCase();
        h.setCodDocente(doc);
        String diaEs = sedeAulaResolver.diaEnEspanol(dia);
        h.setDiaClase(diaEs);

        if (horarioPresencialRepository != null) {
            List<HorarioPresencial> horariosDoc = horarioPresencialRepository.findByCodDocenteIgnoreCase(doc);
            if (horariosDoc != null) {
                for (HorarioPresencial ex : horariosDoc) {
                    if (sedeAulaResolver.parsearDiaEspanol(ex.getDiaClase()) == dia) {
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
            }
            if (h.getClase() != null && !h.getClase().isBlank() && !sedeAulaResolver.esAulaVirtual(h.getClase())) {
                String aula = sedeAulaResolver.normalizarAula(h.getClase());
                List<HorarioPresencial> delSalon = horarioPresencialRepository
                        .findByClaseIgnoreCaseAndDiaClaseIgnoreCase(aula, diaEs);
                if (delSalon != null) {
                    for (HorarioPresencial ex : delSalon) {
                        if (seSolapan(ex.getHoraInicio(), ex.getHoraFin(), h.getHoraInicio(), h.getHoraFin())) {
                            return Optional.of("El salón " + aula + " ya está ocupado por " + ex.getCurso() + ".");
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Conflicto> detectarConflicto(Reprogramacion nueva) {
        if (nueva == null || nueva.getDocenteCodigo() == null || nueva.getFecha() == null
                || nueva.getHoraInicio() == null || nueva.getHoraFin() == null) {
            return Optional.empty();
        }

        // 1. Validar contra el horario regular del docente
        if (horarioPresencialRepository != null) {
            Optional<String> cruceHorario = buscarCruceEnHorariosPresenciales(
                    horarioPresencialRepository.findByCodDocenteIgnoreCase(nueva.getDocenteCodigo()), nueva);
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

        // 3. Validar contra horarios y reprogramaciones de los estudiantes matriculados (con consulta batch si está disponible)
        if (matriculaRepository != null && nueva.getCurso() != null) {
            List<Matricula> inscritos = matriculaRepository.findByCurso(nueva.getCurso());
            if (inscritos != null && !inscritos.isEmpty()) {
                Set<String> estudiantesUnicos = new LinkedHashSet<>();
                for (Matricula ins : inscritos) {
                    if (ins.getEstudianteCodigo() != null && !ins.getEstudianteCodigo().isBlank()) {
                        estudiantesUnicos.add(ins.getEstudianteCodigo());
                    }
                }

                Map<String, List<Matricula>> matsPorEstudiante = cargarMatriculasPorEstudiantes(estudiantesUnicos);
                for (String estudianteCodigo : estudiantesUnicos) {
                    List<Matricula> cursosEstudiante = matsPorEstudiante.getOrDefault(estudianteCodigo, List.of());
                    for (Matricula m : cursosEstudiante) {
                        if (m.getCurso() == null && (m.getCodCurso() == null || m.getCodCurso().isBlank())) {
                            continue;
                        }
                        if (horarioPresencialRepository != null) {
                            List<HorarioPresencial> hps = buscarHorariosPorMatricula(m);
                            Optional<String> cruceEstHorario = buscarCruceEnHorariosPresenciales(hps, nueva, m.getSeccion());
                            if (cruceEstHorario.isPresent()) {
                                return Optional.of(new Conflicto(cruceEstHorario.get(), estudianteCodigo, null));
                            }
                        }
                        if (reprogramacionRepository != null && m.getCurso() != null) {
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

        // 4. Validar disponibilidad física del salón (consultas filtradas por aula y día/fecha, sin findAll)
        if (nueva.getAula() != null && !nueva.getAula().isBlank()) {
            String aulaSolicitada = sedeAulaResolver.normalizarAula(nueva.getAula());
            if (horarioPresencialRepository != null) {
                String diaEs = sedeAulaResolver.diaEnEspanol(nueva.getFecha().getDayOfWeek());
                List<HorarioPresencial> mismosSalones = horarioPresencialRepository
                        .findByClaseIgnoreCaseAndDiaClaseIgnoreCase(aulaSolicitada, diaEs);
                Optional<String> cruceSalonHorario = buscarCruceEnHorariosPresenciales(mismosSalones, nueva);
                if (cruceSalonHorario.isPresent()) {
                    return Optional.of(new Conflicto(cruceSalonHorario.get(), null, aulaSolicitada));
                }
            }
            if (reprogramacionRepository != null) {
                List<Reprogramacion> mismasReprogs = reprogramacionRepository
                        .findByAulaIgnoreCaseAndFecha(aulaSolicitada, nueva.getFecha());
                Optional<String> cruceSalonReprog = buscarCruceEnReprogramaciones(mismasReprogs, nueva);
                if (cruceSalonReprog.isPresent()) {
                    return Optional.of(new Conflicto(cruceSalonReprog.get(), null, aulaSolicitada));
                }
            }
        }

        return Optional.empty();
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

    public Integer obtenerAforoDeAula(String aula) {
        if (aula == null || aula.isBlank() || horarioPresencialRepository == null) {
            return null;
        }
        return horarioPresencialRepository.obtenerAforoMaximoDeAula(aula.trim().toUpperCase());
    }

    public List<HorarioPresencial> buscarHorariosPorMatricula(Matricula m) {
        if (horarioPresencialRepository == null || m == null) {
            return List.of();
        }
        List<HorarioPresencial> hps = null;
        if (m.getCodCurso() != null && !m.getCodCurso().isBlank()) {
            hps = horarioPresencialRepository.findByCodCurso(m.getCodCurso().trim());
        }
        if ((hps == null || hps.isEmpty()) && m.getCurso() != null && !m.getCurso().isBlank()) {
            hps = horarioPresencialRepository.findByCurso(m.getCurso().trim());
        }
        return hps != null ? hps : List.of();
    }

    public Optional<String> buscarCruceEnHorariosPresenciales(List<HorarioPresencial> horarios, Reprogramacion nueva) {
        return buscarCruceEnHorariosPresenciales(horarios, nueva, null);
    }

    public Optional<String> buscarCruceEnHorariosPresenciales(
            List<HorarioPresencial> horarios, Reprogramacion nueva, String seccionFiltro) {
        if (horarios == null || nueva == null || nueva.getFecha() == null) {
            return Optional.empty();
        }
        DayOfWeek diaDeLaFecha = nueva.getFecha().getDayOfWeek();
        for (HorarioPresencial h : horarios) {
            if (seccionFiltro != null && !seccionFiltro.isBlank()
                    && h.getSeccion() != null && !seccionFiltro.trim().equalsIgnoreCase(h.getSeccion().trim())) {
                continue;
            }
            if (sedeAulaResolver.parsearDiaEspanol(h.getDiaClase()) == diaDeLaFecha) {
                if (seSolapan(h.getHoraInicio(), h.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin())) {
                    return Optional.ofNullable(h.getCurso());
                }
            }
        }
        return Optional.empty();
    }

    public Optional<String> buscarCruceEnReprogramaciones(List<Reprogramacion> previas, Reprogramacion nueva) {
        if (previas == null || nueva == null || nueva.getFecha() == null) {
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

    private Optional<String> validarBufferTrasladoInterSede(List<HorarioPresencial> horariosDoc, Reprogramacion nueva) {
        if (horariosDoc == null || nueva.getAula() == null || nueva.getAula().isBlank()) {
            return Optional.empty();
        }
        DayOfWeek diaNueva = nueva.getFecha().getDayOfWeek();
        for (HorarioPresencial hp : horariosDoc) {
            if (sedeAulaResolver.parsearDiaEspanol(hp.getDiaClase()) != diaNueva) {
                continue;
            }
            if (!sedeAulaResolver.sonSedesDistintas(hp.getClase(), nueva.getAula())) {
                continue;
            }
            long gap = calcularIntervaloMinutos(hp.getHoraInicio(), hp.getHoraFin(), nueva.getHoraInicio(), nueva.getHoraFin());
            if (gap < INTERVALO_TRASLADO_MIN) {
                return Optional.of("Intervalo de traslado inter-sede insuficiente (" + gap
                        + " min): se requieren al menos " + INTERVALO_TRASLADO_MIN
                        + " minutos entre " + sedeAulaResolver.obtenerSedeDeAula(hp.getClase())
                        + " (" + hp.getClase() + ") y " + sedeAulaResolver.obtenerSedeDeAula(nueva.getAula())
                        + " (" + nueva.getAula() + ").");
            }
        }
        return Optional.empty();
    }

    private Map<String, List<Matricula>> cargarMatriculasPorEstudiantes(Set<String> codigos) {
        Map<String, List<Matricula>> mapa = new HashMap<>();
        if (matriculaRepository == null || codigos.isEmpty()) {
            return mapa;
        }
        List<Matricula> batch = matriculaRepository.findByEstudianteCodigoIn(codigos);
        if (batch != null && !batch.isEmpty()) {
            for (Matricula m : batch) {
                if (m.getEstudianteCodigo() != null) {
                    mapa.computeIfAbsent(m.getEstudianteCodigo(), k -> new ArrayList<>()).add(m);
                }
            }
            return mapa;
        }
        for (String est : codigos) {
            List<Matricula> individuales = matriculaRepository.findByEstudianteCodigo(est);
            if (individuales != null && !individuales.isEmpty()) {
                mapa.put(est, individuales);
            }
        }
        return mapa;
    }

    public long calcularIntervaloMinutos(LocalTime ini1, LocalTime fin1, LocalTime ini2, LocalTime fin2) {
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
