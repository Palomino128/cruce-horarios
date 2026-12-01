package utp.edu.pe.cruce_horarios.model.dto;

public record SalonDetalleDTO(
        String codigoAula,
        String tipoSalon,
        String tipoClaseEjemplo,
        String modalidad,
        String modalidadEtiqueta,
        boolean esAulaVirtual,
        String entornoClase,
        int inscritos,
        int aforo,
        int cuposDisponibles,
        double porcentajeOcupacion,
        long totalClases
) {}
