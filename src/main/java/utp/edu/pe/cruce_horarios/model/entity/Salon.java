package utp.edu.pe.cruce_horarios.model.entity;

import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;

/**
 * Modelo de dominio para un salón limpio de la universidad (sin los 2 caracteres iniciales, ej. A0102, GS0104).
 */
public class Salon {

    private String codigoAula;
    private TipoSalonClase tipoSalon;
    private Integer aforoMaximo;
    private Modalidad modalidad;

    public Salon() {}

    public Salon(String codigoAula, TipoSalonClase tipoSalon, Integer aforoMaximo, Modalidad modalidad) {
        this.codigoAula = codigoAula;
        this.tipoSalon = tipoSalon;
        this.aforoMaximo = aforoMaximo;
        this.modalidad = modalidad;
    }

    public String getCodigoAula() { return codigoAula; }
    public void setCodigoAula(String codigoAula) { this.codigoAula = codigoAula; }

    public TipoSalonClase getTipoSalon() { return tipoSalon; }
    public void setTipoSalon(TipoSalonClase tipoSalon) { this.tipoSalon = tipoSalon; }

    public Integer getAforoMaximo() { return aforoMaximo; }
    public void setAforoMaximo(Integer aforoMaximo) { this.aforoMaximo = aforoMaximo; }

    public Modalidad getModalidad() { return modalidad; }
    public void setModalidad(Modalidad modalidad) { this.modalidad = modalidad; }
}
