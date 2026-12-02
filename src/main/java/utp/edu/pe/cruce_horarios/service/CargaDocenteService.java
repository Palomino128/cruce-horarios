package utp.edu.pe.cruce_horarios.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Calcula la carga horaria regular deduplicada por curso|seccion|dia|horaInicio|horaFin,
 * reporta las horas de recuperación registradas aparte (sin sumarlas a la carga contractual,
 * ya que reemplazan clases perdidas) y valida topes contractuales
 * (<= 28 hrs Tiempo Parcial y 33 a 38 hrs Tiempo Completo).
 */
@Service
public class CargaDocenteService {

    private final HorarioPresencialRepository horarioPresencialRepository;
    private final ReprogramacionRepository reprogramacionRepository;
    private final DocenteRepository docenteRepository;
    private final SedeAulaResolver sedeAulaResolver;

    @Autowired
    public CargaDocenteService(
            HorarioPresencialRepository horarioPresencialRepository,
            ReprogramacionRepository reprogramacionRepository,
            @Autowired(required = false) DocenteRepository docenteRepository,
            SedeAulaResolver sedeAulaResolver) {
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.docenteRepository = docenteRepository;
        this.sedeAulaResolver = sedeAulaResolver != null ? sedeAulaResolver : new SedeAulaResolver();
    }

    public List<HorarioPresencial> obtenerCargaRegularDocente(String docenteCodigo) {
        if (docenteCodigo == null || docenteCodigo.isBlank() || horarioPresencialRepository == null) {
            return List.of();
        }
        String doc = docenteCodigo.trim().toUpperCase();
        List<HorarioPresencial> presenciales = horarioPresencialRepository.findByCodDocenteIgnoreCase(doc);
        if (presenciales == null || presenciales.isEmpty()) {
            return List.of();
        }

        List<HorarioPresencial> resultado = new ArrayList<>();
        Set<String> firmas = new HashSet<>();

        for (HorarioPresencial hp : presenciales) {
            if (hp == null || hp.getCurso() == null || hp.getCurso().isBlank()) {
                continue;
            }
            DayOfWeek dia = sedeAulaResolver.parsearDiaEspanol(hp.getDiaClase());
            if (dia == null || hp.getHoraInicio() == null || hp.getHoraFin() == null) {
                continue;
            }
            String key = construirFirmaDeduplicacion(hp, dia);
            if (firmas.add(key)) {
                resultado.add(hp);
            }
        }

        resultado.sort(Comparator
                .comparing((HorarioPresencial h) -> {
                    DayOfWeek d = sedeAulaResolver.parsearDiaEspanol(h.getDiaClase());
                    return d != null ? d.getValue() : 9;
                })
                .thenComparing(h -> h.getHoraInicio() != null ? h.getHoraInicio() : LocalTime.MIN));
        return resultado;
    }

    public String construirFirmaDeduplicacion(HorarioPresencial hp, DayOfWeek dia) {
        String curso = hp.getCurso() == null ? "" : hp.getCurso().trim().toUpperCase();
        String seccion = hp.getSeccion() == null ? "" : hp.getSeccion().trim().toUpperCase();
        return curso + "|" + seccion + "|" + dia.name() + "|" + hp.getHoraInicio() + "|" + hp.getHoraFin();
    }

    public Optional<String> validarLimiteHorasContrato(TipoContratoDocente contrato, double horasTotales) {
        TipoContratoDocente regimen = contrato != null ? contrato : TipoContratoDocente.TIEMPO_PARCIAL;
        double redondeadas = Math.round(horasTotales * 10.0) / 10.0;
        if (regimen == TipoContratoDocente.TIEMPO_PARCIAL && redondeadas > regimen.getHorasMaximas()) {
            return Optional.of("Límite contractual excedido (Tiempo Parcial): " + redondeadas
                    + " hrs supera el máximo permitido de " + regimen.getHorasMaximas() + " hrs semanales.");
        }
        if (regimen == TipoContratoDocente.TIEMPO_COMPLETO) {
            if (redondeadas > regimen.getHorasMaximas()) {
                return Optional.of("Límite contractual excedido (Tiempo Completo): " + redondeadas
                        + " hrs supera el máximo permitido de " + regimen.getHorasMaximas() + " hrs semanales.");
            }
            if (redondeadas < regimen.getHorasMinimas()) {
                return Optional.of("Carga fuera de rango contractual (Tiempo Completo): " + redondeadas
                        + " hrs está por debajo del mínimo de " + regimen.getHorasMinimas()
                        + " hrs (rango obligatorio: 33 a 38 hrs semanales).");
            }
        }
        return Optional.empty();
    }

    public CruceHorarioService.ResumenCargaDocente calcularResumenCargaDocente(String docenteCodigo) {
        String doc = docenteCodigo == null ? "" : docenteCodigo.trim().toUpperCase();
        List<HorarioPresencial> cargaRegular = obtenerCargaRegularDocente(doc);

        double horasReg = 0.0;
        for (HorarioPresencial hp : cargaRegular) {
            if (hp.getHorasProg() != null && hp.getHorasProg().doubleValue() > 0) {
                horasReg += hp.getHorasProg().doubleValue();
            } else if (hp.getHoraInicio() != null && hp.getHoraFin() != null) {
                long min = Math.max(0, Duration.between(hp.getHoraInicio(), hp.getHoraFin()).toMinutes());
                horasReg += Math.round((min / 45.0) * 10.0) / 10.0;
            }
        }
        horasReg = Math.round(horasReg * 10.0) / 10.0;

        double horasRecup = 0.0;
        if (reprogramacionRepository != null && !doc.isBlank()) {
            List<Reprogramacion> reprogs = reprogramacionRepository.findByDocenteCodigo(doc);
            if (reprogs != null) {
                for (Reprogramacion r : reprogs) {
                    if ("RECHAZADO".equalsIgnoreCase(r.getEstado())) {
                        continue;
                    }
                    if (r.getHoraInicio() != null && r.getHoraFin() != null) {
                        long min = Math.max(0, Duration.between(r.getHoraInicio(), r.getHoraFin()).toMinutes());
                        horasRecup += Math.round((min / 45.0) * 10.0) / 10.0;
                    }
                }
            }
        }
        horasRecup = Math.round(horasRecup * 10.0) / 10.0;

        TipoContratoDocente contrato = TipoContratoDocente.fromHorasSemanales(horasReg);
        if (docenteRepository != null && !doc.isBlank()) {
            Optional<Docente> optDoc = docenteRepository.findByCodigo(doc);
            if (optDoc.isPresent() && optDoc.get().getTipoContrato() != null) {
                contrato = optDoc.get().getTipoContrato();
            }
        }

        // Las horas de recuperación reemplazan una clase perdida, por lo que no se suman a la carga contractual total
        double cargaTotal = horasReg;
        double margen = Math.round((contrato.getHorasMaximas() - cargaTotal) * 10.0) / 10.0;
        Optional<String> alerta = validarLimiteHorasContrato(contrato, cargaTotal);
        boolean excede = cargaTotal > contrato.getHorasMaximas();
        boolean fueraDeRango = alerta.isPresent();

        return new CruceHorarioService.ResumenCargaDocente(
                doc,
                contrato.name(),
                contrato.getEtiqueta(),
                contrato.getHorasMinimas(),
                contrato.getHorasMaximas(),
                horasReg,
                horasRecup,
                cargaTotal,
                margen,
                excede,
                fueraDeRango,
                alerta.orElse("")
        );
    }
}
