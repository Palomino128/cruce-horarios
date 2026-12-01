package utp.edu.pe.cruce_horarios.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Entity
@Table(name = "horarios")
public class Horario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "docente_codigo", nullable = false, length = 50)
    private String docenteCodigo;

    @Column(name = "cod_curso", length = 40)
    private String codCurso;

    @Column(name = "curso", nullable = false, length = 150)
    private String curso;

    @Column(name = "seccion", length = 30)
    private String seccion;

    @Column(name = "horas_prog")
    private Integer horasProg;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia", nullable = false, length = 20)
    private DayOfWeek dia;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(name = "hora_inicio", nullable = false, length = 20)
    private LocalTime horaInicio;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(name = "hora_fin", nullable = false, length = 20)
    private LocalTime horaFin;

    @Column(name = "aula", length = 50)
    private String aula;

    @Column(name = "modalidad", length = 40)
    private String modalidad = Modalidad.PRESENCIAL.name();

    @Column(name = "tipo_clase", length = 80)
    private String tipoClase = "Teoría Presencial";

    @Column(name = "tipo_salon", length = 20)
    private String tipoSalon = TipoSalonClase.TEORIA.name();

    @Column(name = "inscritos")
    private Integer inscritos;

    @Column(name = "aforo")
    private Integer aforo;

    @Column(name = "carrera", length = 150)
    private String carrera;

    @Column(name = "coordinador_codigo", length = 30)
    private String coordinadorCodigo;

    @Column(name = "coordinador_nombre", length = 180)
    private String coordinadorNombre;

    public Horario() {}

    public Horario(String docenteCodigo, String curso, DayOfWeek dia, LocalTime horaInicio, LocalTime horaFin) {
        this.docenteCodigo = docenteCodigo;
        this.curso = curso;
        this.dia = dia;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
    }

    public Horario(String docenteCodigo, String curso, DayOfWeek dia, LocalTime horaInicio, LocalTime horaFin, String aula) {
        this(docenteCodigo, curso, dia, horaInicio, horaFin);
        this.aula = aula;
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
        return u.startsWith("AV") || "A0000".equals(u) || u.startsWith("TV")
                || "REMOTO".equals(u) || "VIRTUAL".equals(u);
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
