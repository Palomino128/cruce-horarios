package utp.edu.pe.cruce_horarios.model.dto;

import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReprogramacionResponseDTO(
        Long id,
        String codigoSolicitud,
        Long horarioOrigenId,
        String docenteCodigo,
        String codCurso,
        String curso,
        String seccion,
        LocalDate fechaOriginal,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        String aula,
        String aulaAsignada,
        boolean esAulaVirtual,
        String entornoClase,
        String modalidad,
        String tipoClase,
        String tipoSalon,
        Integer cantidadAlumnos,
        Integer aforoSalon,
        Double porcentajeAsistencia,
        String estado,
        String motivo,
        String observacionCoordinador,
        Integer semanaAcademica
) {
    public static ReprogramacionResponseDTO fromEntity(Reprogramacion r) {
        if (r == null) {
            return null;
        }
        return new ReprogramacionResponseDTO(
                r.getId(),
                r.getCodigoSolicitud(),
                r.getHorarioOrigenId(),
                r.getDocenteCodigo(),
                r.getCodCurso(),
                r.getCurso(),
                r.getSeccion(),
                r.getFechaOriginal(),
                r.getFecha(),
                r.getHoraInicio(),
                r.getHoraFin(),
                r.getAula(),
                r.getAula(),
                r.getEsAulaVirtual(),
                r.getEntornoClase(),
                r.getModalidad(),
                r.getTipoClase(),
                r.getTipoSalon(),
                r.getCantidadAlumnos(),
                r.getAforoSalon(),
                r.getPorcentajeAsistencia(),
                r.getEstado(),
                r.getMotivo(),
                r.getObservacionCoordinador(),
                r.getSemanaAcademica()
        );
    }
}
