package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.CargaDocenteService;
import utp.edu.pe.cruce_horarios.service.CruceHorarioService;
import utp.edu.pe.cruce_horarios.service.SedeAulaResolver;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CargaDocenteServiceTest {

    @Mock
    private HorarioPresencialRepository horarioPresencialRepository;

    @Mock
    private ReprogramacionRepository reprogramacionRepository;

    @Mock
    private DocenteRepository docenteRepository;

    private CargaDocenteService cargaDocenteService;

    @BeforeEach
    void setUp() {
        cargaDocenteService = new CargaDocenteService(
                horarioPresencialRepository,
                reprogramacionRepository,
                docenteRepository,
                new SedeAulaResolver()
        );
    }

    @Test
    void debeDeduplicarSesionesYSumarReprogramacionesNoRechazadas() {
        HorarioPresencial s1 = new HorarioPresencial();
        s1.setCodDocente("DOC-500");
        s1.setCurso("ALGORITMOS");
        s1.setSeccion("101");
        s1.setDiaClase("Lunes");
        s1.setHoraInicio(LocalTime.of(8, 0));
        s1.setHoraFin(LocalTime.of(9, 30));
        s1.setHorasProg(BigDecimal.valueOf(2));
        s1.setClase("A101");

        HorarioPresencial s1DupSalon = new HorarioPresencial();
        s1DupSalon.setCodDocente("DOC-500");
        s1DupSalon.setCurso("ALGORITMOS");
        s1DupSalon.setSeccion("101");
        s1DupSalon.setDiaClase("Lunes");
        s1DupSalon.setHoraInicio(LocalTime.of(8, 0));
        s1DupSalon.setHoraFin(LocalTime.of(9, 30));
        s1DupSalon.setHorasProg(BigDecimal.valueOf(2));
        s1DupSalon.setClase("A102");

        Reprogramacion aprobada = new Reprogramacion(
                "DOC-500", "ALGORITMOS", LocalDate.of(2026, 9, 12),
                LocalTime.of(10, 30), LocalTime.of(12, 0), "A101");
        aprobada.setEstado("CONFIRMADO"); // 90 min = 2 horas académicas

        Reprogramacion rechazada = new Reprogramacion(
                "DOC-500", "ALGORITMOS", LocalDate.of(2026, 9, 13),
                LocalTime.of(10, 30), LocalTime.of(12, 0), "A101");
        rechazada.setEstado("RECHAZADO");

        Docente doc = new Docente("DOC-500", "Luis", "Vargas");
        doc.setTipoContrato(TipoContratoDocente.TIEMPO_PARCIAL);

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-500")).thenReturn(List.of(s1, s1DupSalon));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-500")).thenReturn(List.of(aprobada, rechazada));
        when(docenteRepository.findByCodigo("DOC-500")).thenReturn(Optional.of(doc));

        CruceHorarioService.ResumenCargaDocente resumen = cargaDocenteService.calcularResumenCargaDocente("DOC-500");
        assertEquals(2.0, resumen.horasRegularesSemana());
        assertEquals(2.0, resumen.horasRecuperacion());
        assertEquals(2.0, resumen.cargaTotal());
        assertEquals(26.0, resumen.margenDisponible());
        assertEquals("TIEMPO_PARCIAL", resumen.tipoContrato());
        assertFalse(resumen.excedeLimite());
    }

    @Test
    void debeValidarTopesDeTiempoParcialYTiempoCompleto() {
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_PARCIAL, 28.0).isEmpty());
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_PARCIAL, 29.0).isPresent());
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 33.0).isEmpty());
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 38.0).isEmpty());
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 32.0).isPresent());
        assertTrue(cargaDocenteService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 39.0).isPresent());
    }
}
