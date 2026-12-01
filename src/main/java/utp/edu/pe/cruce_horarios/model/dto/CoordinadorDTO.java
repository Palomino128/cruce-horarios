package utp.edu.pe.cruce_horarios.model.dto;

import utp.edu.pe.cruce_horarios.model.entity.Coordinador;

public record CoordinadorDTO(
        Long id,
        String codigo,
        String nombreCompleto,
        String correo,
        String carrera
) {
    public static CoordinadorDTO fromEntity(Coordinador c) {
        if (c == null) {
            return null;
        }
        return new CoordinadorDTO(
                c.getId(),
                c.getCodigo(),
                c.getNombreCompleto(),
                c.getCorreo(),
                c.getCarrera()
        );
    }
}
