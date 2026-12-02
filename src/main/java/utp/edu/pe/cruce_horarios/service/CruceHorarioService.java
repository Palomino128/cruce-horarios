package utp.edu.pe.cruce_horarios.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.edu.pe.cruce_horarios.exception.RecursoNoEncontradoException;
import utp.edu.pe.cruce_horarios.exception.ReglaNegocioException;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Fachada orquestadora ligera que delega las responsabilidades de dominio a:
 * {@link SedeAulaResolver}, {@link CargaDocenteService}, {@link ValidadorCruceService}
 * y {@link DisponibilidadService}, y encapsula las operaciones transaccionales de escritura.
 */
@Service
public class CruceHorarioService {

    @Autowired
    private HorarioPresencialRepository horarioPresencialRepository;

    @Autowired
    private ReprogramacionRepository reprogramacionRepository;

    @Autowired
    private MatriculaRepository matriculaRepository;

    @Autowired(required = false)
    private DocenteRepository docenteRepository;

    @Autowired(required = false)
    private SedeAulaResolver sedeAulaResolver;

    @Autowired(required = false)
    private CargaDocenteService cargaDocenteService;

    @Autowired(required = false)
    private ValidadorCruceService validadorCruceService;

    @Autowired(required = false)
    private DisponibilidadService disponibilidadService;

    public CruceHorarioService() {}

    public CruceHorarioService(HorarioPresencialRepository horarioPresencialRepository,
                               ReprogramacionRepository reprogramacionRepository) {
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.reprogramacionRepository = reprogramacionRepository;
    }

    public CruceHorarioService(HorarioPresencialRepository horarioPresencialRepository,
                               ReprogramacionRepository reprogramacionRepository,
                               MatriculaRepository matriculaRepository) {
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.matriculaRepository = matriculaRepository;
    }

    public CruceHorarioService(HorarioPresencialRepository horarioPresencialRepository,
                               ReprogramacionRepository reprogramacionRepository,
                               MatriculaRepository matriculaRepository,
                               DocenteRepository docenteRepository) {
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.matriculaRepository = matriculaRepository;
        this.docenteRepository = docenteRepository;
    }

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

    public record ResultadoRegistroReprogramacion(boolean ok, String mensaje, Reprogramacion reprogramacion) {}

    @Autowired(required = false)
    private NotificacionService notificacionService;

    private SedeAulaResolver resolver() {
        if (sedeAulaResolver == null) {
            sedeAulaResolver = new SedeAulaResolver(horarioPresencialRepository);
        }
        return sedeAulaResolver;
    }

    private CargaDocenteService cargaDocente() {
        if (cargaDocenteService == null) {
            cargaDocenteService = new CargaDocenteService(
                    horarioPresencialRepository, reprogramacionRepository, docenteRepository, resolver());
        }
        return cargaDocenteService;
    }

    private ValidadorCruceService validador() {
        if (validadorCruceService == null) {
            validadorCruceService = new ValidadorCruceService(
                    horarioPresencialRepository, reprogramacionRepository, matriculaRepository, resolver());
        }
        return validadorCruceService;
    }

    private DisponibilidadService disponibilidad() {
        if (disponibilidadService == null) {
            disponibilidadService = new DisponibilidadService(
                    horarioPresencialRepository, reprogramacionRepository, matriculaRepository, resolver(), validador());
        }
        return disponibilidadService;
    }

    // --- Delegación a DisponibilidadService ---

    public int calcularSemanaAcademica(LocalDate fecha) {
        return disponibilidad().calcularSemanaAcademica(fecha);
    }

    public DisponibilidadPresencial calcularAsistenciaEstimada(
            String codCurso, String seccion, String cursoFallback,
            LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        return disponibilidad().calcularAsistenciaEstimada(codCurso, seccion, cursoFallback, fecha, horaInicio, horaFin);
    }

    public DisponibilidadPresencial calcularDisponibilidadPresencial(Reprogramacion nueva) {
        return disponibilidad().calcularDisponibilidadPresencial(nueva);
    }

    public List<OpcionRecuperacion> recomendarOpcionesRecuperacion(String docenteCodigo, String curso) {
        return disponibilidad().recomendarOpcionesRecuperacion(docenteCodigo, curso);
    }

    public List<OpcionRecuperacion> recomendarOpcionesRecuperacion(
            String docenteCodigo, String curso, String codCurso, String seccion) {
        return disponibilidad().recomendarOpcionesRecuperacion(docenteCodigo, curso, codCurso, seccion);
    }

    // --- Delegación a CargaDocenteService ---

    public Optional<String> validarLimiteHorasContrato(TipoContratoDocente contrato, double horasTotales) {
        return cargaDocente().validarLimiteHorasContrato(contrato, horasTotales);
    }

    public ResumenCargaDocente calcularResumenCargaDocente(String docenteCodigo) {
        return cargaDocente().calcularResumenCargaDocente(docenteCodigo);
    }

    public List<HorarioPresencial> obtenerCargaRegularDocente(String docenteCodigo) {
        return cargaDocente().obtenerCargaRegularDocente(docenteCodigo);
    }

    // --- Delegación a SedeAulaResolver ---

    public boolean esCodigoAulaVirtual(String aula) {
        return resolver().esAulaVirtual(aula);
    }

    public DayOfWeek parsearDiaEspanol(String diaTexto) {
        return resolver().parsearDiaEspanol(diaTexto);
    }

    public String diaEnEspanol(DayOfWeek dia) {
        return resolver().diaEnEspanol(dia);
    }

    public Optional<String> validarFormatoAulaUtp(String aula) {
        return resolver().validarFormatoAulaUtp(aula);
    }

    public String obtenerSedeDeAula(String aula) {
        return resolver().obtenerSedeDeAula(aula);
    }

    // --- Delegación a ValidadorCruceService ---

    public Optional<String> validarReglasAcademicas(Reprogramacion nueva) {
        return validador().validarReglasAcademicas(nueva);
    }

    public Optional<String> validarHorarioRegular(HorarioPresencial h) {
        return validador().validarHorarioRegular(h);
    }

    public Integer obtenerAforoDeAula(String aula) {
        return validador().obtenerAforoDeAula(aula);
    }

    public boolean existeCruce(Reprogramacion nueva) {
        return validador().existeCruce(nueva);
    }

    public Optional<String> obtenerCursoEnConflicto(Reprogramacion nueva) {
        return validador().obtenerCursoEnConflicto(nueva);
    }

    public Optional<String> obtenerMensajeConflicto(Reprogramacion nueva) {
        return validador().obtenerMensajeConflicto(nueva);
    }

    public boolean seSolapan(LocalTime inicio1, LocalTime fin1, LocalTime inicio2, LocalTime fin2) {
        return validador().seSolapan(inicio1, fin1, inicio2, fin2);
    }

    // --- Orquestación y operaciones transaccionales ---

    public Optional<String> autocompletarYValidarOrigenDocente(Reprogramacion nueva) {
        if (nueva == null || nueva.getDocenteCodigo() == null || nueva.getDocenteCodigo().isBlank()) {
            return Optional.of("El código del docente es obligatorio.");
        }
        String doc = nueva.getDocenteCodigo().trim().toUpperCase();
        nueva.setDocenteCodigo(doc);

        List<HorarioPresencial> cargaDocente = obtenerCargaRegularDocente(doc);
        if (cargaDocente.isEmpty()) {
            return Optional.empty();
        }

        HorarioPresencial origen = null;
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
        boolean origenVirtual = origen.getEsAulaVirtual()
                || esCodigoAulaVirtual(origen.getClase())
                || Modalidad.fromTexto(origen.getModalidad()) == Modalidad.REMOTO;
        nueva.setEsAulaVirtual(origenVirtual);
        if (origenVirtual && (nueva.getAula() == null || nueva.getAula().isBlank())) {
            nueva.setAula(esCodigoAulaVirtual(origen.getClase()) ? origen.getClase().trim().toUpperCase() : "AV001");
        }
        if (origen.getInscritos() != null && origen.getInscritos() > 0) {
            nueva.setCantidadAlumnos(origen.getInscritos());
        }
        return Optional.empty();
    }

    @Transactional
    public ResultadoRegistroReprogramacion registrarReprogramacion(Reprogramacion reprogramacion) {
        if (reprogramacion == null) {
            return new ResultadoRegistroReprogramacion(false, "Los datos de la reprogramación son obligatorios.", null);
        }
        if (reprogramacion.getAula() != null && !reprogramacion.getAula().isBlank()) {
            reprogramacion.setAula(resolver().normalizarAula(reprogramacion.getAula()));
        }

        Optional<String> origenError = autocompletarYValidarOrigenDocente(reprogramacion);
        if (origenError.isPresent()) {
            return new ResultadoRegistroReprogramacion(false, origenError.get(), null);
        }

        Optional<String> reglaIncumplida = validarReglasAcademicas(reprogramacion);
        if (reglaIncumplida.isPresent()) {
            return new ResultadoRegistroReprogramacion(false, reglaIncumplida.get(), null);
        }

        DisponibilidadPresencial disp = (reprogramacion.getCodCurso() != null && !reprogramacion.getCodCurso().isBlank()
                && reprogramacion.getSeccion() != null && !reprogramacion.getSeccion().isBlank())
                ? calcularAsistenciaEstimada(reprogramacion.getCodCurso(), reprogramacion.getSeccion(),
                        reprogramacion.getCurso(), reprogramacion.getFecha(),
                        reprogramacion.getHoraInicio(), reprogramacion.getHoraFin())
                : calcularDisponibilidadPresencial(reprogramacion);
        reprogramacion.setPorcentajeAsistencia(disp.porcentajeAsistencia());

        Modalidad mod = Modalidad.fromTexto(reprogramacion.getModalidad());
        reprogramacion.setModalidad(mod.name());
        if (reprogramacion.getTipoClase() == null || reprogramacion.getTipoClase().isBlank()) {
            reprogramacion.setTipoClase(mod == Modalidad.REMOTO ? "Teoría Remoto" : "Teoría Presencial");
        }
        reprogramacion.setTipoSalon(TipoSalonClase.fromTipoClase(reprogramacion.getTipoClase()).name());

        if (mod == Modalidad.REMOTO) {
            if (reprogramacion.getAula() == null || reprogramacion.getAula().isBlank()) {
                reprogramacion.setAula("AV001");
            }
        } else if (reprogramacion.getAula() == null || reprogramacion.getAula().isBlank()) {
            String aulaCurso = horarioPresencialRepository != null
                    ? horarioPresencialRepository.findByCurso(reprogramacion.getCurso()).stream()
                            .map(HorarioPresencial::getClase)
                            .filter(a -> a != null && !a.isBlank())
                            .findFirst()
                            .orElse("A101")
                    : "A101";
            reprogramacion.setAula(aulaCurso);
        }
        if (reprogramacion.getCantidadAlumnos() == null || reprogramacion.getCantidadAlumnos() <= 0) {
            reprogramacion.setCantidadAlumnos(disp.totalEstudiantes() > 0 ? disp.totalEstudiantes() : 25);
        }
        if (reprogramacion.getAforoSalon() == null && mod != Modalidad.REMOTO) {
            Integer aforo = obtenerAforoDeAula(reprogramacion.getAula());
            reprogramacion.setAforoSalon(aforo != null && aforo > 0 ? aforo : 40);
        }
        if (reprogramacion.getEstado() == null || reprogramacion.getEstado().isBlank()) {
            reprogramacion.setEstado("SOLICITADO");
        }
        if (reprogramacion.getMotivo() == null || reprogramacion.getMotivo().isBlank()) {
            reprogramacion.setMotivo("Recuperación programada");
        }
        if (reprogramacion.getSemanaAcademica() == null && reprogramacion.getFecha() != null) {
            reprogramacion.setSemanaAcademica(calcularSemanaAcademica(reprogramacion.getFecha()));
        }

        Reprogramacion guardada = reprogramacionRepository.save(reprogramacion);
        if (guardada.getCodigoSolicitud() == null || guardada.getCodigoSolicitud().isBlank()) {
            guardada.setCodigoSolicitud(String.format("#REP-2026-%04d", guardada.getId()));
            guardada = reprogramacionRepository.save(guardada);
        }
        if (notificacionService != null) {
            notificacionService.notificarSolicitudACoordinadores(guardada);
        }

        ResumenCargaDocente resumenCarga = calcularResumenCargaDocente(guardada.getDocenteCodigo());
        String avisoContrato = resumenCarga.excedeLimite() ? " [AVISO: " + resumenCarga.alertaContrato() + "]" : "";
        String tipoSesionTexto = "PRACTICA".equalsIgnoreCase(guardada.getTipoSalon()) ? "Clase Práctica" : "Clase Teórica";
        String entornoTexto = guardada.getEsAulaVirtual()
                ? "Clase Virtual (Aula " + guardada.getAula() + ")"
                : "Aula Física (" + guardada.getAula() + ")";

        String mensaje = disp.conCruce() == 0
                ? "Reprogramación de " + tipoSesionTexto + " — " + entornoTexto
                        + " (Semana " + guardada.getSemanaAcademica() + ") registrada sin cruces." + avisoContrato
                : "Reprogramación de " + tipoSesionTexto + " — " + entornoTexto
                        + " (Semana " + guardada.getSemanaAcademica() + ") registrada (asistencia estimada de estudiantes: "
                        + disp.porcentajeAsistencia() + "%)." + avisoContrato;
        return new ResultadoRegistroReprogramacion(true, mensaje, guardada);
    }

    @Transactional
    public Reprogramacion confirmarReprogramacion(Long id, String observacion) {
        Reprogramacion reprog = reprogramacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la reprogramación con ID " + id + "."));
        reprog.setEstado("CONFIRMADO");
        if (observacion != null && !observacion.isBlank()) {
            reprog.setObservacionCoordinador(observacion.trim());
        }
        Reprogramacion guardada = reprogramacionRepository.save(reprog);
        if (notificacionService != null) {
            notificacionService.notificarAprobacionADocenteYEstudiantes(guardada);
        }
        return guardada;
    }

    @Transactional
    public Reprogramacion rechazarReprogramacion(Long id, String observacion) {
        if (observacion == null || observacion.isBlank()) {
            throw new ReglaNegocioException("Debe indicar el motivo por el cual se rechaza la reprogramación.");
        }
        Reprogramacion reprog = reprogramacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la reprogramación con ID " + id + "."));
        reprog.setEstado("RECHAZADO");
        String obs = observacion.trim();
        reprog.setObservacionCoordinador(obs);
        Reprogramacion guardada = reprogramacionRepository.save(reprog);
        if (notificacionService != null) {
            notificacionService.notificarRechazoADocente(guardada, obs);
        }
        return guardada;
    }

    @Transactional
    public void eliminarReprogramacion(Long id) {
        if (reprogramacionRepository.findById(id).isEmpty()) {
            throw new RecursoNoEncontradoException("No se encontró la reprogramación con ID " + id + ".");
        }
        reprogramacionRepository.deleteById(id);
    }

    @Transactional
    public HorarioPresencial registrarHorarioRegular(HorarioPresencial horario) {
        Optional<String> error = validarHorarioRegular(horario);
        if (error.isPresent()) {
            throw new ReglaNegocioException(error.get());
        }
        return horarioPresencialRepository.save(horario);
    }

    private static final int MAX_CURSOS_POR_ESTUDIANTE = 10;

    @Transactional
    public Matricula registrarMatricula(String estudianteCodigo, String curso) {
        if (estudianteCodigo == null || estudianteCodigo.isBlank() || curso == null || curso.isBlank()) {
            throw new ReglaNegocioException("Código de estudiante y curso son obligatorios.");
        }
        String estCod = estudianteCodigo.trim().toUpperCase();
        String cursoNorm = curso.trim();
        List<Matricula> actuales = matriculaRepository.findByEstudianteCodigo(estCod);
        boolean yaMatriculado = actuales.stream()
                .anyMatch(m -> cursoNorm.equalsIgnoreCase(m.getCurso()));
        if (yaMatriculado) {
            throw new ReglaNegocioException("El estudiante " + estCod + " ya está matriculado en " + cursoNorm + ".");
        }
        long cursosDistintos = actuales.stream()
                .map(Matricula::getCurso)
                .filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase())
                .distinct()
                .count();
        if (cursosDistintos >= MAX_CURSOS_POR_ESTUDIANTE) {
            throw new ReglaNegocioException("El estudiante " + estCod + " alcanzó el máximo permitido de "
                    + MAX_CURSOS_POR_ESTUDIANTE + " cursos matriculados.");
        }
        return matriculaRepository.save(new Matricula(estCod, cursoNorm));
    }

    @Transactional(readOnly = true)
    public List<Reprogramacion> listarTodasReprogramaciones() {
        return reprogramacionRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Reprogramacion> listarReprogramacionesPorDocente(String codigo) {
        return reprogramacionRepository.findByDocenteCodigo(codigo);
    }

    @Transactional(readOnly = true)
    public List<Matricula> listarMatriculas() {
        return matriculaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<HorarioPresencial> listarTodosHorarios() {
        return horarioPresencialRepository.findAll();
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

    public List<HorarioPresencial> obtenerHorariosEstudiante(String estudianteCodigo) {
        List<HorarioPresencial> resultado = new ArrayList<>();
        if (matriculaRepository == null || horarioPresencialRepository == null
                || estudianteCodigo == null || estudianteCodigo.isBlank()) {
            return resultado;
        }
        String estNorm = estudianteCodigo.trim().toUpperCase();
        List<Matricula> matriculas = matriculaRepository.findByEstudianteCodigo(estNorm);
        if (matriculas == null || matriculas.isEmpty()) {
            matriculas = matriculaRepository.findByEstudianteCodigo(estudianteCodigo);
        }
        if (matriculas == null || matriculas.isEmpty()) {
            return resultado;
        }

        Set<String> firmas = new HashSet<>();
        for (Matricula m : matriculas) {
            List<HorarioPresencial> hps = validador().buscarHorariosPorMatricula(m);
            if (hps.isEmpty()) {
                continue;
            }
            for (HorarioPresencial hp : hps) {
                if (m.getSeccion() != null && !m.getSeccion().isBlank()
                        && hp.getSeccion() != null && !m.getSeccion().trim().equalsIgnoreCase(hp.getSeccion().trim())) {
                    continue;
                }
                DayOfWeek dia = parsearDiaEspanol(hp.getDiaClase());
                if (dia == null || hp.getHoraInicio() == null || hp.getHoraFin() == null) {
                    continue;
                }
                String key = cargaDocente().construirFirmaDeduplicacion(hp, dia);
                if (firmas.add(key)) {
                    resultado.add(hp);
                }
            }
        }
        resultado.sort(Comparator
                .comparing((HorarioPresencial h) -> {
                    DayOfWeek d = parsearDiaEspanol(h.getDiaClase());
                    return d != null ? d.getValue() : 9;
                })
                .thenComparing(h -> h.getHoraInicio() != null ? h.getHoraInicio() : LocalTime.MIN));
        return resultado;
    }
}
