package utp.edu.pe.cruce_horarios.model.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReprogramacionRequestDTO(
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
        String modalidad,
        String tipoClase,
        Integer cantidadAlumnos,
        Integer aforoSalon,
        String motivo
) {}
