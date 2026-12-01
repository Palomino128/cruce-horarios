package utp.edu.pe.cruce_horarios.model.dto;

import jakarta.validation.constraints.NotBlank;
import utp.edu.pe.cruce_horarios.model.entity.Estudiante;

public record EstudianteDTO(
        Long id,
        @NotBlank(message = "El código del estudiante es obligatorio.")
        String codigo,
        String nombres,
        String apellidos,
        String nombreCompleto,
        String carrera
) {
    public static EstudianteDTO fromEntity(Estudiante e) {
        if (e == null) {
            return null;
        }
        return new EstudianteDTO(
                e.getId(),
                e.getCodigo(),
                e.getNombres(),
                e.getApellidos(),
                e.getNombreCompleto(),
                e.getCarrera()
        );
    }
}
