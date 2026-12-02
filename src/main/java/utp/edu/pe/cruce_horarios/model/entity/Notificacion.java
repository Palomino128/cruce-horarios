package utp.edu.pe.cruce_horarios.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "notificaciones")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "destinatario_codigo", nullable = false, length = 60)
    private String destinatarioCodigo;

    @Column(name = "destinatario_rol", nullable = false, length = 30)
    private String destinatarioRol;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo; // SOLICITUD | CONFIRMADA | RECHAZADA

    @Column(name = "titulo", nullable = false, length = 160)
    private String titulo;

    @Column(name = "mensaje", nullable = false, length = 600)
    private String mensaje;

    @Column(name = "reprogramacion_id")
    private Long reprogramacionId;

    @Column(name = "leida", nullable = false)
    private boolean leida = false;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn = LocalDateTime.now();

    public Notificacion() {}

    public Notificacion(String destinatarioCodigo, String destinatarioRol, String tipo,
                        String titulo, String mensaje, Long reprogramacionId) {
        this.destinatarioCodigo = destinatarioCodigo;
        this.destinatarioRol = destinatarioRol;
        this.tipo = tipo;
        this.titulo = titulo;
        this.mensaje = mensaje;
        this.reprogramacionId = reprogramacionId;
        this.leida = false;
        this.creadaEn = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDestinatarioCodigo() { return destinatarioCodigo; }
    public void setDestinatarioCodigo(String destinatarioCodigo) { this.destinatarioCodigo = destinatarioCodigo; }

    public String getDestinatarioRol() { return destinatarioRol; }
    public void setDestinatarioRol(String destinatarioRol) { this.destinatarioRol = destinatarioRol; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }

    public Long getReprogramacionId() { return reprogramacionId; }
    public void setReprogramacionId(Long reprogramacionId) { this.reprogramacionId = reprogramacionId; }

    public boolean isLeida() { return leida; }
    public void setLeida(boolean leida) { this.leida = leida; }

    public LocalDateTime getCreadaEn() { return creadaEn; }
    public void setCreadaEn(LocalDateTime creadaEn) { this.creadaEn = creadaEn; }
}
