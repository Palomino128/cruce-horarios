package utp.edu.pe.cruce_horarios.model.enums;

public enum TipoSalonClase {
    TEORIA("Teoría"),
    PRACTICA("Práctica");

    private final String etiqueta;

    TipoSalonClase(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static TipoSalonClase fromTipoClase(String tipoClase) {
        if (tipoClase == null || tipoClase.isBlank()) {
            return TEORIA;
        }
        String norm = tipoClase.trim().toUpperCase();
        if (norm.contains("PRACT") || norm.contains("PRÁCT") || norm.contains("LAB")) {
            return PRACTICA;
        }
        return TEORIA;
    }
}
