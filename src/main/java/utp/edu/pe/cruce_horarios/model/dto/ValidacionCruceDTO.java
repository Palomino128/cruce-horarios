package utp.edu.pe.cruce_horarios.model.dto;

import java.util.List;

public record ValidacionCruceDTO(
        boolean valido,
        boolean docenteDisponible,
        boolean aulaDisponible,
        boolean capacidadSuficiente,
        String modalidad,
        String aula,
        Integer inscritos,
        Integer aforo,
        double porcentajeAsistencia,
        String mensaje,
        List<String> estudiantesConCruce
) {}
