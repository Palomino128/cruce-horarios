package utp.edu.pe.cruce_horarios.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;

@Entity
@Table(name = "docentes")
public class Docente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(name = "nombres", length = 150)
    private String nombres;

    @Column(name = "apellidos", length = 150)
    private String apellidos;

    @Column(name = "nombre_completo", unique = true, length = 220)
    private String nombreCompleto;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_contrato", length = 30)
    private TipoContratoDocente tipoContrato = TipoContratoDocente.TIEMPO_PARCIAL;

    @JsonIgnore
    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    public Docente() {}

    public Docente(String codigo, String nombres, String apellidos) {
        this.codigo = codigo;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.nombreCompleto = construirNombreCompleto(nombres, apellidos, codigo);
    }

    @PrePersist
    @PreUpdate
    private void syncNombreCompleto() {
        if (this.nombreCompleto == null || this.nombreCompleto.isBlank()) {
            this.nombreCompleto = construirNombreCompleto(this.nombres, this.apellidos, this.codigo);
        }
    }

    private static String construirNombreCompleto(String n, String a, String fallback) {
        String full = ((n == null ? "" : n.trim()) + " " + (a == null ? "" : a.trim())).trim();
        return full.isEmpty() ? fallback : full;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }

    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }

    public String getNombreCompleto() {
        return nombreCompleto != null && !nombreCompleto.isBlank()
                ? nombreCompleto
                : construirNombreCompleto(nombres, apellidos, codigo);
    }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }

    public TipoContratoDocente getTipoContrato() {
        return tipoContrato != null ? tipoContrato : TipoContratoDocente.TIEMPO_PARCIAL;
    }
    public void setTipoContrato(TipoContratoDocente tipoContrato) { this.tipoContrato = tipoContrato; }

    public String getTipoContratoEtiqueta() {
        return getTipoContrato().getEtiqueta();
    }

    public int getHorasMinimasSemanales() {
        return getTipoContrato().getHorasMinimas();
    }

    public int getHorasMaximasSemanales() {
        return getTipoContrato().getHorasMaximas();
    }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
