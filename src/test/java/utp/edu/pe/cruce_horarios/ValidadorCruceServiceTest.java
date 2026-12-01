package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.SedeAulaResolver;
import utp.edu.pe.cruce_horarios.service.ValidadorCruceService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ValidadorCruceServiceTest {

    @Mock
    private HorarioPresencialRepository horarioPresencialRepository;

    @Mock
    private ReprogramacionRepository reprogramacionRepository;

    @Mock
    private MatriculaRepository matriculaRepository;

    private ValidadorCruceService validador;

    @BeforeEach
    void setUp() {
        validador = new ValidadorCruceService(
                horarioPresencialRepository,
                reprogramacionRepository,
                matriculaRepository,
                new SedeAulaResolver(horarioPresencialRepository)
        );
    }

    @Test
    void debeRechazarTrasladoInsuficienteEntreSedesDistintas() {
        HorarioPresencial claseTacna = new HorarioPresencial();
        claseTacna.setCodDocente("DOC-700");
        claseTacna.setCurso("ESTADISTICA");
        claseTacna.setDiaClase("Lunes");
        claseTacna.setHoraInicio(LocalTime.of(8, 0));
        claseTacna.setHoraFin(LocalTime.of(9, 30));
        claseTacna.setClase("A101"); // Sede Tacna y Arica

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-700")).thenReturn(List.of(claseTacna));

        // 0 min de margen hacia Sede Parra 1 (C302) -> debe exigir >= 15 min
        Reprogramacion sinMargen = new Reprogramacion(
                "DOC-700", "ESTADISTICA", LocalDate.of(2026, 9, 7),
                LocalTime.of(9, 30), LocalTime.of(11, 0), "C302");

        Optional<String> error = validador.validarReglasAcademicas(sinMargen);
        assertTrue(error.isPresent());
        assertTrue(error.get().contains("inter-sede"));

        // Con 15 min de margen (9:45 - 11:15) y aula libre -> válido y sin findAll()
        when(reprogramacionRepository.findByDocenteCodigo("DOC-700")).thenReturn(Collections.emptyList());
        when(reprogramacionRepository.findByAulaIgnoreCaseAndFecha("C302", LocalDate.of(2026, 9, 7)))
                .thenReturn(Collections.emptyList());
        when(horarioPresencialRepository.findByClaseIgnoreCaseAndDiaClaseIgnoreCase("C302", "Lunes"))
                .thenReturn(Collections.emptyList());

        Reprogramacion conMargen = new Reprogramacion(
                "DOC-700", "ESTADISTICA", LocalDate.of(2026, 9, 7),
                LocalTime.of(9, 45), LocalTime.of(11, 15), "C302");

        assertTrue(validador.validarReglasAcademicas(conMargen).isEmpty());
        verify(reprogramacionRepository, never()).findAll();
        verify(horarioPresencialRepository, never()).findAll();
    }
}
