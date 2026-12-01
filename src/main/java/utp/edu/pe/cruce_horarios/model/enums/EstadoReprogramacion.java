package utp.edu.pe.cruce_horarios.model.enums;

public enum EstadoReprogramacion {
    PENDIENTE("Pendiente"),
    APROBADA("Aprobada"),
    RECHAZADA("Rechazada");

    private final String etiqueta;

    EstadoReprogramacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static EstadoReprogramacion fromTexto(String estado) {
        if (estado == null || estado.isBlank()) {
            return PENDIENTE;
        }
        String norm = estado.trim().toUpperCase();
        if (norm.startsWith("CONF") || norm.startsWith("APROB")) {
            return APROBADA;
        }
        if (norm.startsWith("RECH")) {
            return RECHAZADA;
        }
        return PENDIENTE;
    }
}
