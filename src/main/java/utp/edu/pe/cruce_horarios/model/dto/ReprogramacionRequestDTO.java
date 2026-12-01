package utp.edu.pe.cruce_horarios.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReprogramacionRequestDTO(
        Long horarioOrigenId,
        @NotBlank(message = "El código del docente es obligatorio.")
        String docenteCodigo,
        String codCurso,
        @NotBlank(message = "El nombre del curso es obligatorio.")
        String curso,
        String seccion,
        LocalDate fechaOriginal,
        @NotNull(message = "La fecha de reprogramación es obligatoria.")
        LocalDate fecha,
        @NotNull(message = "La hora de inicio es obligatoria.")
        LocalTime horaInicio,
        @NotNull(message = "La hora de fin es obligatoria.")
        LocalTime horaFin,
        String aula,
        Boolean esAulaVirtual,
        String modalidad,
        String tipoClase,
        String tipoSalon,
        Integer cantidadAlumnos,
        Integer aforoSalon,
        String motivo,
        Integer semanaAcademica
) {
    public Reprogramacion toEntity() {
        Reprogramacion r = new Reprogramacion();
        r.setHorarioOrigenId(horarioOrigenId);
        r.setDocenteCodigo(docenteCodigo);
        r.setCodCurso(codCurso);
        r.setCurso(curso);
        r.setSeccion(seccion);
        r.setFechaOriginal(fechaOriginal);
        r.setFecha(fecha);
        r.setHoraInicio(horaInicio);
        r.setHoraFin(horaFin);
        r.setAula(aula);
        if (esAulaVirtual != null) {
            r.setEsAulaVirtual(esAulaVirtual);
        }
        if (modalidad != null && !modalidad.isBlank()) {
            r.setModalidad(modalidad);
        }
        if (tipoClase != null && !tipoClase.isBlank()) {
            r.setTipoClase(tipoClase);
        }
        if (tipoSalon != null && !tipoSalon.isBlank()) {
            r.setTipoSalon(tipoSalon);
        }
        r.setCantidadAlumnos(cantidadAlumnos);
        r.setAforoSalon(aforoSalon);
        r.setMotivo(motivo);
        r.setSemanaAcademica(semanaAcademica);
        return r;
    }
}
