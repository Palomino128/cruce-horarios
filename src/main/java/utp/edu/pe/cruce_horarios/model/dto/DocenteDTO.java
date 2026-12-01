package utp.edu.pe.cruce_horarios.model.dto;

import jakarta.validation.constraints.NotBlank;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;

public record DocenteDTO(
        Long id,
        @NotBlank(message = "El código del docente es obligatorio.")
        String codigo,
        String nombres,
        String apellidos,
        String nombreCompleto,
        TipoContratoDocente tipoContrato,
        String tipoContratoEtiqueta,
        Integer horasMinimasSemanales,
        Integer horasMaximasSemanales
) {
    public static DocenteDTO fromEntity(Docente d) {
        if (d == null) {
            return null;
        }
        return new DocenteDTO(
                d.getId(),
                d.getCodigo(),
                d.getNombres(),
                d.getApellidos(),
                d.getNombreCompleto(),
                d.getTipoContrato(),
                d.getTipoContratoEtiqueta(),
                d.getHorasMinimasSemanales(),
                d.getHorasMaximasSemanales()
        );
    }
}
