package utp.edu.pe.cruce_horarios.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "reprogramaciones")
public class Reprogramacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_solicitud", length = 40)
    private String codigoSolicitud;

    @Column(name = "horario_origen_id")
    private Long horarioOrigenId;

    @Column(name = "docente_codigo", nullable = false, length = 50)
    private String docenteCodigo;

    @Column(name = "cod_curso", length = 40)
    private String codCurso;

    @Column(name = "curso", nullable = false, length = 150)
    private String curso;

    @Column(name = "seccion", length = 30)
    private String seccion;

    @Convert(converter = LocalDateStringConverter.class)
    @Column(name = "fecha_original", length = 20)
    private LocalDate fechaOriginal;

    @Convert(converter = LocalDateStringConverter.class)
    @Column(name = "fecha", nullable = false, length = 20)
    private LocalDate fecha;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(name = "hora_inicio", nullable = false, length = 20)
    private LocalTime horaInicio;

    @Convert(converter = LocalTimeStringConverter.class)
    @Column(name = "hora_fin", nullable = false, length = 20)
    private LocalTime horaFin;

    @Column(name = "aula", length = 50)
    private String aula;

    @Column(name = "es_aula_virtual")
    private Boolean esAulaVirtual;

    @Column(name = "modalidad", length = 40)
    private String modalidad = Modalidad.PRESENCIAL.name();

    @Column(name = "tipo_clase", length = 80)
    private String tipoClase = "Teoría Presencial";

    @Column(name = "tipo_salon", length = 20)
    private String tipoSalon = TipoSalonClase.TEORIA.name();

    @Column(name = "cantidad_alumnos")
    private Integer cantidadAlumnos;

    @Column(name = "aforo_salon")
    private Integer aforoSalon;

    @Column(name = "estado", length = 30)
    private String estado = "SOLICITADO";

    @Column(name = "motivo", length = 250)
    private String motivo;

    @Column(name = "observacion_coordinador", length = 250)
    private String observacionCoordinador;

    @Column(name = "porcentaje_asistencia")
    private Double porcentajeAsistencia;

    @Column(name = "semana_academica")
    private Integer semanaAcademica;

    public Reprogramacion() {}

    public Reprogramacion(String docenteCodigo, String curso, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        this.docenteCodigo = docenteCodigo;
        this.curso = curso;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
    }

    public Reprogramacion(String docenteCodigo, String curso, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, String aula) {
        this(docenteCodigo, curso, fecha, horaInicio, horaFin);
        this.aula = aula;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCodigoSolicitud() { return codigoSolicitud; }
    public void setCodigoSolicitud(String codigoSolicitud) { this.codigoSolicitud = codigoSolicitud; }

    public Long getHorarioOrigenId() { return horarioOrigenId; }
    public void setHorarioOrigenId(Long horarioOrigenId) { this.horarioOrigenId = horarioOrigenId; }

    public String getDocenteCodigo() { return docenteCodigo; }
    public void setDocenteCodigo(String docenteCodigo) { this.docenteCodigo = docenteCodigo; }

    public String getCodCurso() { return codCurso; }
    public void setCodCurso(String codCurso) { this.codCurso = codCurso; }

    public String getCurso() { return curso; }
    public void setCurso(String curso) { this.curso = curso; }

    public String getSeccion() { return seccion; }
    public void setSeccion(String seccion) { this.seccion = seccion; }

    public LocalDate getFechaOriginal() { return fechaOriginal; }
    public void setFechaOriginal(LocalDate fechaOriginal) { this.fechaOriginal = fechaOriginal; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }

    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }

    public String getAula() { return aula; }
    public void setAula(String aula) { this.aula = aula; }

    public boolean getEsAulaVirtual() {
        if (esAulaVirtual != null) {
            return esAulaVirtual;
        }
        if (aula == null || aula.isBlank()) {
            return false;
        }
        String u = aula.trim().toUpperCase();
        return u.startsWith("AV") || "A0000".equals(u) || u.startsWith("TV")
                || "REMOTO".equals(u) || "VIRTUAL".equals(u);
    }
    public void setEsAulaVirtual(Boolean esAulaVirtual) { this.esAulaVirtual = esAulaVirtual; }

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
        return tipoSalon != null && !tipoSalon.isBlank()
                ? tipoSalon
                : TipoSalonClase.fromTipoClase(tipoClase).name();
    }
    public void setTipoSalon(String tipoSalon) { this.tipoSalon = tipoSalon; }

    public Integer getCantidadAlumnos() { return cantidadAlumnos; }
    public void setCantidadAlumnos(Integer cantidadAlumnos) { this.cantidadAlumnos = cantidadAlumnos; }

    public Integer getAforoSalon() { return aforoSalon; }
    public void setAforoSalon(Integer aforoSalon) { this.aforoSalon = aforoSalon; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public String getObservacionCoordinador() { return observacionCoordinador; }
    public void setObservacionCoordinador(String observacionCoordinador) { this.observacionCoordinador = observacionCoordinador; }

    public Double getPorcentajeAsistencia() { return porcentajeAsistencia; }
    public void setPorcentajeAsistencia(Double porcentajeAsistencia) { this.porcentajeAsistencia = porcentajeAsistencia; }

    public Integer getSemanaAcademica() { return semanaAcademica; }
    public void setSemanaAcademica(Integer semanaAcademica) { this.semanaAcademica = semanaAcademica; }
}
