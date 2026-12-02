package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.DisponibilidadService;
import utp.edu.pe.cruce_horarios.service.SedeAulaResolver;
import utp.edu.pe.cruce_horarios.service.ValidadorCruceService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DisponibilidadServiceTest {

    @Mock
    private HorarioPresencialRepository horarioPresencialRepository;

    @Mock
    private ReprogramacionRepository reprogramacionRepository;

    @Mock
    private MatriculaRepository matriculaRepository;

    private DisponibilidadService disponibilidadService;

    @BeforeEach
    void setUp() {
        SedeAulaResolver resolver = new SedeAulaResolver(horarioPresencialRepository);
        ValidadorCruceService validador = new ValidadorCruceService(
                horarioPresencialRepository, reprogramacionRepository, matriculaRepository, resolver);
        disponibilidadService = new DisponibilidadService(
                horarioPresencialRepository, reprogramacionRepository, matriculaRepository, resolver, validador);
    }

    @Test
    void debeCalcularSemanaAcademicaDentroDeRango1A18() {
        assertEquals(1, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2026, 8, 10)));
        assertEquals(2, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2026, 8, 17)));
        assertEquals(17, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2026, 12, 2)));
        assertEquals(18, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2026, 12, 7)));
        assertEquals(1, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2026, 1, 1)));
        assertEquals(18, disponibilidadService.calcularSemanaAcademica(LocalDate.of(2027, 3, 1)));
    }

    @Test
    void debeFiltrarAulasLibresPorAforoTipoYEntornoVirtual() {
        HorarioPresencial ocupada = new HorarioPresencial();
        ocupada.setClase("A101");
        ocupada.setDiaClase("Lunes");
        ocupada.setHoraInicio(LocalTime.of(8, 45));
        ocupada.setHoraFin(LocalTime.of(10, 15));

        when(horarioPresencialRepository.findByDiaClaseIgnoreCase("Lunes")).thenReturn(List.of(ocupada));
        when(horarioPresencialRepository.listarAulasConAforo()).thenReturn(List.of(
                new Object[]{"A101", 40},
                new Object[]{"B204", 20},
                new Object[]{"C302", 45},
                new Object[]{"AV010", 60}
        ));
        when(horarioPresencialRepository.obtenerTiposDeSalonPorAula("C302")).thenReturn(List.of("TEORIA"));

        List<DisponibilidadService.AulaDisponibleDTO> fisicas = disponibilidadService.listarAulasLibres(
                "Lunes", LocalTime.of(8, 45), LocalTime.of(10, 15), 30, "TEORIA", false);
        assertEquals(1, fisicas.size());
        assertEquals("C302", fisicas.get(0).clase());
        assertEquals(SedeAulaResolver.SEDE_PARRA_1, fisicas.get(0).sede());

        List<DisponibilidadService.AulaDisponibleDTO> virtuales = disponibilidadService.listarAulasLibres(
                "Lunes", LocalTime.of(8, 45), LocalTime.of(10, 15), 30, "", true);
        assertEquals(1, virtuales.size());
        assertEquals("AV010", virtuales.get(0).clase());
        assertTrue(virtuales.get(0).esAulaVirtual());
    }
}
