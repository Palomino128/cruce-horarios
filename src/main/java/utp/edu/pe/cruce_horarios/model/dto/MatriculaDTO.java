package utp.edu.pe.cruce_horarios.model.dto;

import jakarta.validation.constraints.NotBlank;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;

public record MatriculaDTO(
        Long id,
        @NotBlank(message = "El código de estudiante es obligatorio.")
        String estudianteCodigo,
        String estudianteNombreCompleto,
        String codCurso,
        @NotBlank(message = "El nombre del curso es obligatorio.")
        String curso,
        String seccion,
        String carrera
) {
    public static MatriculaDTO fromEntity(Matricula m) {
        if (m == null) {
            return null;
        }
        return new MatriculaDTO(
                m.getId(),
                m.getEstudianteCodigo(),
                m.getEstudianteNombreCompleto(),
                m.getCodCurso(),
                m.getCurso(),
                m.getSeccion(),
                m.getCarrera()
        );
    }
}
