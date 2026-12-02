package utp.edu.pe.cruce_horarios.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Encapsula la normalización de códigos de salón (CLASE), la detección estricta de aulas virtuales (AV*),
 * la validación de formato de pabellones/sótanos y la resolución de sedes UTP Arequipa.
 */
@Service
public class SedeAulaResolver {

    public static final String SEDE_TACNA_ARICA = "Tacna y Arica";
    public static final String SEDE_PARRA_1 = "Parra 1";
    public static final String SEDE_PARRA_2 = "Parra 2";
    public static final String SEDE_VIRTUAL = "Virtual";

    private static final Pattern PATTERN_TACNA_ARICA = Pattern.compile("^[AB](S0?1\\d{2}|0?[1-9]\\d{2})$");
    private static final Pattern PATTERN_PARRA_1 = Pattern.compile("^[C-G](S0?[12]\\d{2}|0?[1-9]\\d{2})$");
    private static final Pattern PATTERN_PARRA_2 = Pattern.compile("^[HI](S0?[12]\\d{2}|0?[1-9]\\d{2})$");
    private static final Pattern PATTERN_TACNA_SOTANO_EXCEDIDO = Pattern.compile("^[AB]S[2-9]\\d{2}$");
    private static final Pattern PATTERN_PARRA1_SOTANO_EXCEDIDO = Pattern.compile("^[C-G]S[3-9]\\d{2}$");
    private static final Pattern PATTERN_PARRA2_SOTANO_EXCEDIDO = Pattern.compile("^[HI]S[3-9]\\d{2}$");

    private final HorarioPresencialRepository horarioPresencialRepository;

    @Autowired
    public SedeAulaResolver(@Autowired(required = false) HorarioPresencialRepository horarioPresencialRepository) {
        this.horarioPresencialRepository = horarioPresencialRepository;
    }

    public SedeAulaResolver() {
        this(null);
    }

    public String normalizarAula(String aula) {
        if (aula == null) {
            return null;
        }
        String trimmed = aula.trim().toUpperCase();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Regla estricta de aula virtual: únicamente códigos que comienzan con AV
     * (o los literales explícitos de entorno REMOTO / VIRTUAL).
     * Nunca marca A0000 ni TV como aula virtual.
     */
    public boolean esAulaVirtual(String aula) {
        String norm = normalizarAula(aula);
        if (norm == null) {
            return false;
        }
        return norm.startsWith("AV") || "REMOTO".equals(norm) || "VIRTUAL".equals(norm);
    }

    /**
     * Resuelve la sede en Arequipa: Tacna y Arica, Parra 1, Parra 2 o Virtual.
     */
    public String resolverSede(String aula) {
        String norm = normalizarAula(aula);
        if (norm == null) {
            return "Sede UTP";
        }
        if (esAulaVirtual(norm)) {
            return SEDE_VIRTUAL;
        }
        char pab = norm.charAt(0);
        if (pab == 'A' || pab == 'B') {
            return SEDE_TACNA_ARICA;
        }
        if (pab >= 'C' && pab <= 'G') {
            return SEDE_PARRA_1;
        }
        if (pab == 'H' || pab == 'I') {
            return SEDE_PARRA_2;
        }
        return "Sede UTP";
    }

    /**
     * Devuelve la etiqueta descriptiva de sede (ej. "Sede Tacna y Arica", "Sede Parra 1", "Sede Parra 2").
     */
    public String obtenerSedeDeAula(String aula) {
        String sede = resolverSede(aula);
        return switch (sede) {
            case SEDE_TACNA_ARICA -> "Sede Tacna y Arica";
            case SEDE_PARRA_1 -> "Sede Parra 1";
            case SEDE_PARRA_2 -> "Sede Parra 2";
            case SEDE_VIRTUAL -> "Aula Virtual";
            default -> "Sede UTP";
        };
    }

    /**
     * Indica si dos aulas físicas pertenecen a sedes distintas en Arequipa
     * (requiriendo buffer de traslado inter-sede).
     */
    public boolean sonSedesDistintas(String aula1, String aula2) {
        String n1 = normalizarAula(aula1);
        String n2 = normalizarAula(aula2);
        if (n1 == null || n2 == null || esAulaVirtual(n1) || esAulaVirtual(n2)) {
            return false;
        }
        String s1 = resolverSede(n1);
        String s2 = resolverSede(n2);
        if ("Sede UTP".equals(s1) || "Sede UTP".equals(s2)) {
            return false;
        }
        return !s1.equals(s2);
    }

    public Optional<String> validarFormatoAulaUtp(String aula) {
        String clean = normalizarAula(aula);
        if (clean == null) {
            return Optional.empty();
        }
        if (horarioPresencialRepository != null) {
            List<HorarioPresencial> existentes = horarioPresencialRepository.findByClaseIgnoreCase(clean);
            if (existentes != null && !existentes.isEmpty()) {
                return Optional.empty();
            }
        }
        char pab = clean.charAt(0);
        if (pab == 'A' || pab == 'B') {
            if (PATTERN_TACNA_ARICA.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_TACNA_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Tacna y Arica (pabellones A y B) las aulas subterráneas solo llegan al piso -1 (ej. AS101, BS102).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Tacna y Arica: use A/B + piso (ej. A101) o S1xx para sótano -1 (ej. AS101).");
        }
        if (pab >= 'C' && pab <= 'G') {
            if (PATTERN_PARRA_1.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_PARRA1_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Parra 1 (pabellones C–G) las aulas subterráneas solo llegan hasta el piso -2 (ej. CS101, DS201).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Parra 1: use C–G + piso (ej. C302) o S1xx/S2xx para sótano -1/-2 (ej. DS201).");
        }
        if (pab == 'H' || pab == 'I') {
            if (PATTERN_PARRA_2.matcher(clean).matches()) {
                return Optional.empty();
            }
            if (PATTERN_PARRA2_SOTANO_EXCEDIDO.matcher(clean).matches()) {
                return Optional.of("Aula inválida (" + clean
                        + "): en Sede Parra 2 (pabellones H–I) las aulas subterráneas solo llegan hasta el piso -2 (ej. HS101, IS202).");
            }
            return Optional.of("Formato inválido (" + clean
                    + ") para Sede Parra 2: use H–I + piso (ej. H203) o S1xx/S2xx para sótano -1/-2 (ej. HS201).");
        }
        return Optional.of("Pabellón no válido (" + clean
                + "). Las 3 sedes UTP son: Sede Tacna y Arica (A–B, sótano -1: AS101), Sede Parra 1 (C–G, sótano -1/-2: CS101, DS201) y Sede Parra 2 (H–I, sótano -1/-2: HS101, IS202).");
    }

    public DayOfWeek parsearDiaEspanol(String diaTexto) {
        if (diaTexto == null || diaTexto.isBlank()) {
            return null;
        }
        String norm = diaTexto.trim().toUpperCase()
                .replace("Á", "A").replace("É", "E").replace("Í", "I").replace("Ó", "O").replace("Ú", "U");
        return switch (norm) {
            case "LUNES", "MONDAY" -> DayOfWeek.MONDAY;
            case "MARTES", "TUESDAY" -> DayOfWeek.TUESDAY;
            case "MIERCOLES", "WEDNESDAY" -> DayOfWeek.WEDNESDAY;
            case "JUEVES", "THURSDAY" -> DayOfWeek.THURSDAY;
            case "VIERNES", "FRIDAY" -> DayOfWeek.FRIDAY;
            case "SABADO", "SATURDAY" -> DayOfWeek.SATURDAY;
            case "DOMINGO", "SUNDAY" -> DayOfWeek.SUNDAY;
            default -> null;
        };
    }

    public String diaEnEspanol(DayOfWeek dia) {
        if (dia == null) {
            return null;
        }
        return switch (dia) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miercoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sabado";
            case SUNDAY -> "Domingo";
        };
    }
}
