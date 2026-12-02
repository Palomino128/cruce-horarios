package utp.edu.pe.cruce_horarios.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Notificacion;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.NotificacionRepository;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class NotificacionService {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final NotificacionRepository notificacionRepository;
    private final MatriculaRepository matriculaRepository;

    @Autowired
    public NotificacionService(
            NotificacionRepository notificacionRepository,
            @Autowired(required = false) MatriculaRepository matriculaRepository) {
        this.notificacionRepository = notificacionRepository;
        this.matriculaRepository = matriculaRepository;
    }

    @Transactional
    public void notificarSolicitudACoordinadores(Reprogramacion r) {
        if (notificacionRepository == null || r == null) return;
        String titulo = "Nueva solicitud de reprogramación";
        String mensaje = String.format(
                "El docente %s solicitó reprogramar %s para el %s de %s a %s (Salón %s). Motivo: %s.",
                r.getDocenteCodigo(),
                etiquetaCurso(r),
                r.getFecha() != null ? r.getFecha().format(FMT_FECHA) : "—",
                r.getHoraInicio() != null ? r.getHoraInicio().format(FMT_HORA) : "—",
                r.getHoraFin() != null ? r.getHoraFin().format(FMT_HORA) : "—",
                r.getAula() != null && !r.getAula().isBlank() ? r.getAula() : "Por asignar",
                r.getMotivo() != null && !r.getMotivo().isBlank() ? r.getMotivo() : "Recuperación de clase"
        );
        notificacionRepository.save(new Notificacion(
                "COORDINADOR", "COORDINADOR", "SOLICITUD", titulo, truncar(mensaje, 590), r.getId()));
    }

    @Transactional
    public void notificarAprobacionADocenteYEstudiantes(Reprogramacion r) {
        if (notificacionRepository == null || r == null) return;
        String fecha = r.getFecha() != null ? r.getFecha().format(FMT_FECHA) : "—";
        String hi = r.getHoraInicio() != null ? r.getHoraInicio().format(FMT_HORA) : "—";
        String hf = r.getHoraFin() != null ? r.getHoraFin().format(FMT_HORA) : "—";
        String aula = r.getAula() != null && !r.getAula().isBlank() ? r.getAula() : "Por asignar";
        String curso = etiquetaCurso(r);

        List<Notificacion> lote = new ArrayList<>();
        String msgDoc = String.format(
                "Coordinación aprobó tu reprogramación de %s para el %s (%s – %s) en el salón %s.",
                curso, fecha, hi, hf, aula);
        if (r.getDocenteCodigo() != null && !r.getDocenteCodigo().isBlank()) {
            lote.add(new Notificacion(
                    r.getDocenteCodigo().trim().toUpperCase(),
                    "DOCENTE",
                    "CONFIRMADA",
                    "Reprogramación aprobada",
                    truncar(msgDoc, 590),
                    r.getId()));
        }

        if (matriculaRepository != null) {
            List<Matricula> mats = List.of();
            if (r.getCodCurso() != null && !r.getCodCurso().isBlank()
                    && r.getSeccion() != null && !r.getSeccion().isBlank()) {
                mats = matriculaRepository
                        .findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc(
                                r.getCodCurso().trim(), r.getSeccion().trim());
            }
            if ((mats == null || mats.isEmpty()) && r.getCurso() != null && !r.getCurso().isBlank()) {
                mats = matriculaRepository.findByCurso(r.getCurso().trim());
            }
            Set<String> estudiantes = new LinkedHashSet<>();
            if (mats != null) {
                for (Matricula m : mats) {
                    if (m.getEstudianteCodigo() != null && !m.getEstudianteCodigo().isBlank()) {
                        estudiantes.add(m.getEstudianteCodigo().trim().toUpperCase());
                    }
                }
            }
            String msgEst = String.format(
                    "Tu clase de %s (Docente %s) fue reprogramada para el %s de %s a %s en el salón %s.",
                    curso, r.getDocenteCodigo(), fecha, hi, hf, aula);
            String msgEstTrunc = truncar(msgEst, 590);
            for (String estCod : estudiantes) {
                lote.add(new Notificacion(
                        estCod,
                        "ESTUDIANTE",
                        "CONFIRMADA",
                        "Clase reprogramada confirmada",
                        msgEstTrunc,
                        r.getId()));
            }
        }

        if (!lote.isEmpty()) {
            notificacionRepository.saveAll(lote);
        }
    }

    @Transactional
    public void notificarRechazoADocente(Reprogramacion r, String motivoRechazo) {
        if (notificacionRepository == null || r == null
                || r.getDocenteCodigo() == null || r.getDocenteCodigo().isBlank()) {
            return;
        }
        String fecha = r.getFecha() != null ? r.getFecha().format(FMT_FECHA) : "—";
        String hi = r.getHoraInicio() != null ? r.getHoraInicio().format(FMT_HORA) : "—";
        String hf = r.getHoraFin() != null ? r.getHoraFin().format(FMT_HORA) : "—";
        String motivo = motivoRechazo != null && !motivoRechazo.isBlank()
                ? motivoRechazo.trim()
                : "Sin detalle especificado";
        String mensaje = String.format(
                "Coordinación rechazó tu solicitud de %s (%s · %s – %s). Motivo del rechazo: %s",
                etiquetaCurso(r), fecha, hi, hf, motivo);
        notificacionRepository.save(new Notificacion(
                r.getDocenteCodigo().trim().toUpperCase(),
                "DOCENTE",
                "RECHAZADA",
                "Reprogramación rechazada",
                truncar(mensaje, 590),
                r.getId()));
    }

    @Transactional(readOnly = true)
    public List<Notificacion> listarParaUsuario(String codigo, String rol) {
        if (notificacionRepository == null || codigo == null || codigo.isBlank()) {
            return List.of();
        }
        String cod = codigo.trim().toUpperCase();
        if ("COORDINADOR".equalsIgnoreCase(rol)) {
            List<Notificacion> all = notificacionRepository.findForCoordinator(cod, "COORDINADOR");
            return all.size() > 40 ? all.subList(0, 40) : all;
        }
        return notificacionRepository.findTop40ByDestinatarioCodigoIgnoreCaseOrderByCreadaEnDesc(cod);
    }

    @Transactional
    public void marcarLeida(Long id) {
        if (notificacionRepository == null || id == null) return;
        notificacionRepository.findById(id).ifPresent(n -> {
            n.setLeida(true);
            notificacionRepository.save(n);
        });
    }

    @Transactional
    public void marcarTodasLeidas(String codigo, String rol) {
        if (notificacionRepository == null || codigo == null || codigo.isBlank()) return;
        String cod = codigo.trim().toUpperCase();
        if ("COORDINADOR".equalsIgnoreCase(rol)) {
            notificacionRepository.marcarTodasLeidasCoordinador(cod);
        } else {
            notificacionRepository.marcarTodasLeidasPorCodigo(cod);
        }
    }

    private String etiquetaCurso(Reprogramacion r) {
        StringBuilder sb = new StringBuilder();
        if (r.getCodCurso() != null && !r.getCodCurso().isBlank()) {
            sb.append(r.getCodCurso().trim()).append(" — ");
        }
        sb.append(r.getCurso() != null ? r.getCurso().trim() : "Curso");
        if (r.getSeccion() != null && !r.getSeccion().isBlank()) {
            sb.append(" (Sec. ").append(r.getSeccion().trim()).append(")");
        }
        return sb.toString();
    }

    private String truncar(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }
}
