package utp.edu.pe.cruce_horarios.model.enums;

public enum TipoContratoDocente {
    TIEMPO_PARCIAL("Tiempo Parcial (Máx. 28 hrs)", 0, 28),
    TIEMPO_COMPLETO("Tiempo Completo (33 – 38 hrs)", 33, 38);

    private final String etiqueta;
    private final int horasMinimas;
    private final int horasMaximas;

    TipoContratoDocente(String etiqueta, int horasMinimas, int horasMaximas) {
        this.etiqueta = etiqueta;
        this.horasMinimas = horasMinimas;
        this.horasMaximas = horasMaximas;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public int getHorasMinimas() {
        return horasMinimas;
    }

    public int getHorasMaximas() {
        return horasMaximas;
    }

    public static TipoContratoDocente fromHorasSemanales(double horasSemanales) {
        return horasSemanales > 28.0 ? TIEMPO_COMPLETO : TIEMPO_PARCIAL;
    }

    public static TipoContratoDocente fromTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return TIEMPO_PARCIAL;
        }
        String u = texto.trim().toUpperCase();
        if (u.contains("COMPLETO") || u.equals("TC")) {
            return TIEMPO_COMPLETO;
        }
        return TIEMPO_PARCIAL;
    }
}
