package utp.edu.pe.cruce_horarios.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "matriculas",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_matricula_est_codcurso", columnNames = {"estudiante_codigo", "cod_curso"})
        },
        indexes = {
                @Index(name = "idx_mat_codcurso_seccion", columnList = "cod_curso, seccion"),
                @Index(name = "idx_mat_est_codigo", columnList = "estudiante_codigo")
        }
)
public class Matricula {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estudiante_codigo", nullable = false, length = 50)
    private String estudianteCodigo;

    @Column(name = "estudiante_nombre_completo", length = 220)
    private String estudianteNombreCompleto;

    @Column(name = "cod_curso", nullable = false, length = 150)
    private String codCurso;

    @Column(name = "curso", nullable = false, length = 200)
    private String curso;

    @Column(name = "seccion", length = 30)
    private String seccion;

    @Column(name = "carrera", length = 150)
    private String carrera;

    public Matricula() {}

    public Matricula(String estudianteCodigo, String curso) {
        this.estudianteCodigo = estudianteCodigo;
        this.codCurso = curso;
        this.curso = curso;
    }

    public Matricula(String estudianteCodigo, String estudianteNombreCompleto, String codCurso,
                     String curso, String seccion, String carrera) {
        this.estudianteCodigo = estudianteCodigo;
        this.estudianteNombreCompleto = estudianteNombreCompleto;
        this.codCurso = codCurso;
        this.curso = curso;
        this.seccion = seccion;
        this.carrera = carrera;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEstudianteCodigo() { return estudianteCodigo; }
    public void setEstudianteCodigo(String estudianteCodigo) { this.estudianteCodigo = estudianteCodigo; }

    public String getEstudianteNombreCompleto() { return estudianteNombreCompleto; }
    public void setEstudianteNombreCompleto(String estudianteNombreCompleto) { this.estudianteNombreCompleto = estudianteNombreCompleto; }

    public String getCodCurso() { return codCurso; }
    public void setCodCurso(String codCurso) { this.codCurso = codCurso; }

    public String getCurso() { return curso; }
    public void setCurso(String curso) {
        this.curso = curso;
        if (this.codCurso == null || this.codCurso.isBlank()) {
            this.codCurso = curso;
        }
    }

    public String getSeccion() { return seccion; }
    public void setSeccion(String seccion) { this.seccion = seccion; }

    public String getCarrera() { return carrera; }
    public void setCarrera(String carrera) { this.carrera = carrera; }
}
