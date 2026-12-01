package utp.edu.pe.cruce_horarios.model.enums;

public enum Modalidad {
    PRESENCIAL("Presencial"),
    REMOTO("Remoto"),
    SEMIPRESENCIAL("Semiremoto / Semipresencial");

    private final String etiqueta;

    Modalidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static Modalidad fromTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return PRESENCIAL;
        }
        String norm = texto.trim().toUpperCase();
        if (norm.contains("SEMI")) {
            return SEMIPRESENCIAL;
        }
        if (norm.contains("REMOT") || norm.contains("VIRT")) {
            return REMOTO;
        }
        return PRESENCIAL;
    }
}
