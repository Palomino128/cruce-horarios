package utp.edu.pe.cruce_horarios.model.dto;

import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;

import java.math.BigDecimal;
import java.time.LocalTime;

public record HorarioPresencialDTO(
        Long id,
        String coordinadorCodigo,
        String coordinadorCurso,
        String codDocente,
        String nomDocente,
        String codCurso,
        String curso,
        String catalogo,
        String ciclo,
        String seccion,
        String carrera,
        String modalidad,
        String tipoClase,
        String tipoSalon,
        Integer aforo,
        Integer inscritos,
        String grado,
        String diaClase,
        LocalTime horaInicio,
        LocalTime horaFin,
        BigDecimal horasProg,
        String clase,
        boolean esAulaVirtual,
        String entornoClase,
        Integer tiempoTrasladoMin
) {
    public static HorarioPresencialDTO fromEntity(HorarioPresencial hp) {
        if (hp == null) {
            return null;
        }
        return new HorarioPresencialDTO(
                hp.getId(),
                hp.getCoordinadorCodigo(),
                hp.getCoordinadorCurso(),
                hp.getCodDocente(),
                hp.getNomDocente(),
                hp.getCodCurso(),
                hp.getCurso(),
                hp.getCatalogo(),
                hp.getCiclo(),
                hp.getSeccion(),
                hp.getCarrera(),
                hp.getModalidad(),
                hp.getTipoClase(),
                hp.getTipoSalon(),
                hp.getAforo(),
                hp.getInscritos(),
                hp.getGrado(),
                hp.getDiaClase(),
                hp.getHoraInicio(),
                hp.getHoraFin(),
                hp.getHorasProg(),
                hp.getClase(),
                hp.getEsAulaVirtual(),
                hp.getEntornoClase(),
                hp.getTiempoTrasladoMin()
        );
    }
}
