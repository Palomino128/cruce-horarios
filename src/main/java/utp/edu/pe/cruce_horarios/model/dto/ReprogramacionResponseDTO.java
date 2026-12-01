package utp.edu.pe.cruce_horarios.model.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReprogramacionResponseDTO(
        Long id,
        String codigoSolicitud,
        String docenteCodigo,
        String curso,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        String aulaAsignada,
        String modalidad,
        String tipoClase,
        String tipoSalon,
        Integer cantidadAlumnos,
        Integer aforoSalon,
        Double porcentajeAsistencia,
        String estado,
        String motivo,
        String observacionCoordinador
) {}
