package utp.edu.pe.cruce_horarios.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * DTO de lectura/escritura para exponer y recibir sesiones regulares
 * mapeadas directamente desde/hacia {@link HorarioPresencial} sin entidad legacy.
 */
public class HorarioDTO {

    private Long id;
    @NotBlank(message = "El código del docente es obligatorio.")
    private String docenteCodigo;
    private String codCurso;
    @NotBlank(message = "El curso es obligatorio.")
    private String curso;
    private String seccion;
    private Integer horasProg;
    @NotNull(message = "El día de la semana es obligatorio.")
    private DayOfWeek dia;
    @NotNull(message = "La hora de inicio es obligatoria.")
    private LocalTime horaInicio;
    @NotNull(message = "La hora de fin es obligatoria.")
    private LocalTime horaFin;
    private String aula;
    private String modalidad = Modalidad.PRESENCIAL.name();
    private String tipoClase = "Teoría Presencial";
    private String tipoSalon = TipoSalonClase.TEORIA.name();
    private Integer inscritos;
    private Integer aforo;
    private String carrera;
    private String coordinadorCodigo;
    private String coordinadorNombre;

    public HorarioDTO() {}

    public static HorarioDTO fromPresencial(HorarioPresencial hp, DayOfWeek dia) {
        if (hp == null) {
            return null;
        }
        HorarioDTO dto = new HorarioDTO();
        dto.setId(hp.getId());
        dto.setDocenteCodigo(hp.getCodDocente());
        dto.setCodCurso(hp.getCodCurso());
        dto.setCurso(hp.getCurso());
        dto.setSeccion(hp.getSeccion());
        dto.setCarrera(hp.getCarrera());
        dto.setCoordinadorCodigo(hp.getCoordinadorCodigo());
        dto.setCoordinadorNombre(hp.getCoordinadorCurso());
        dto.setDia(dia);
        dto.setHoraInicio(hp.getHoraInicio());
        dto.setHoraFin(hp.getHoraFin());
        dto.setHorasProg(hp.getHorasProg() != null ? hp.getHorasProg().intValue() : null);
        dto.setAula(hp.getClase());
        dto.setModalidad(Modalidad.fromTexto(hp.getModalidad()).name());
        dto.setTipoClase(hp.getTipoClase());
        dto.setTipoSalon(hp.getTipoSalon());
        dto.setInscritos(hp.getInscritos());
        dto.setAforo(hp.getAforo());
        return dto;
    }

    public HorarioPresencial toPresencial(String diaClaseEs) {
        HorarioPresencial hp = new HorarioPresencial();
        hp.setId(this.id);
        hp.setCodDocente(this.docenteCodigo);
        hp.setCodCurso(this.codCurso != null && !this.codCurso.isBlank() ? this.codCurso : "CUR-REG");
        hp.setCurso(this.curso);
        hp.setSeccion(this.seccion);
        hp.setCarrera(this.carrera);
        hp.setCoordinadorCodigo(this.coordinadorCodigo);
        hp.setCoordinadorCurso(this.coordinadorNombre);
        hp.setDiaClase(diaClaseEs);
        hp.setHoraInicio(this.horaInicio);
        hp.setHoraFin(this.horaFin);
        hp.setHorasProg(this.horasProg != null ? BigDecimal.valueOf(this.horasProg) : null);
        hp.setClase(this.aula);
        hp.setModalidad(Modalidad.fromTexto(this.modalidad).name());
        hp.setTipoClase(this.tipoClase);
        hp.setTipoSalon(this.tipoSalon != null ? this.tipoSalon : TipoSalonClase.fromTipoClase(this.tipoClase).name());
        hp.setInscritos(this.inscritos);
        hp.setAforo(this.aforo);
        hp.setEsAulaVirtual(this.getEsAulaVirtual());
        return hp;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDocenteCodigo() { return docenteCodigo; }
    public void setDocenteCodigo(String docenteCodigo) { this.docenteCodigo = docenteCodigo; }

    public String getCodCurso() { return codCurso; }
    public void setCodCurso(String codCurso) { this.codCurso = codCurso; }

    public String getCurso() { return curso; }
    public void setCurso(String curso) { this.curso = curso; }

    public String getSeccion() { return seccion; }
    public void setSeccion(String seccion) { this.seccion = seccion; }

    public Integer getHorasProg() { return horasProg; }
    public void setHorasProg(Integer horasProg) { this.horasProg = horasProg; }

    public DayOfWeek getDia() { return dia; }
    public void setDia(DayOfWeek dia) { this.dia = dia; }

    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }

    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }

    public String getAula() { return aula; }
    public void setAula(String aula) { this.aula = aula; }

    public boolean getEsAulaVirtual() {
        if (aula == null || aula.isBlank()) {
            return false;
        }
        String u = aula.trim().toUpperCase();
        return u.startsWith("AV") || "REMOTO".equals(u) || "VIRTUAL".equals(u);
    }

    public String getEntornoClase() {
        return getEsAulaVirtual() ? "Aula Virtual" : "Aula Física";
    }

    public String getModalidad() { return modalidad; }
    public void setModalidad(String modalidad) { this.modalidad = modalidad; }

    public String getTipoClase() { return tipoClase; }
    public void setTipoClase(String tipoClase) {
        this.tipoClase = tipoClase;
        this.tipoSalon = TipoSalonClase.fromTipoClase(tipoClase).name();
    }

    public String getTipoSalon() {
        return tipoSalon != null ? tipoSalon : TipoSalonClase.fromTipoClase(tipoClase).name();
    }
    public void setTipoSalon(String tipoSalon) { this.tipoSalon = tipoSalon; }

    public Integer getInscritos() { return inscritos; }
    public void setInscritos(Integer inscritos) { this.inscritos = inscritos; }

    public Integer getAforo() { return aforo; }
    public void setAforo(Integer aforo) { this.aforo = aforo; }

    public String getCarrera() { return carrera; }
    public void setCarrera(String carrera) { this.carrera = carrera; }

    public String getCoordinadorCodigo() { return coordinadorCodigo; }
    public void setCoordinadorCodigo(String coordinadorCodigo) { this.coordinadorCodigo = coordinadorCodigo; }

    public String getCoordinadorNombre() { return coordinadorNombre; }
    public void setCoordinadorNombre(String coordinadorNombre) { this.coordinadorNombre = coordinadorNombre; }
}
