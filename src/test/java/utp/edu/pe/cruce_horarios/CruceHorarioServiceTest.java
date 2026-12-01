package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import utp.edu.pe.cruce_horarios.model.entity.HorarioPresencial;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.Modalidad;
import utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.CruceHorarioService;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class CruceHorarioServiceTest {

    @Mock
    private HorarioPresencialRepository horarioPresencialRepository;

    @Mock
    private ReprogramacionRepository reprogramacionRepository;

    @Mock
    private MatriculaRepository matriculaRepository;

    @InjectMocks
    private CruceHorarioService cruceHorarioService;

    private static HorarioPresencial crearHp(
            String doc, String curso, String diaEs, LocalTime hi, LocalTime hf, String aula) {
        HorarioPresencial hp = new HorarioPresencial();
        hp.setCodDocente(doc);
        hp.setCodCurso("CUR-001");
        hp.setCurso(curso);
        hp.setSeccion("1001");
        hp.setDiaClase(diaEs);
        hp.setHoraInicio(hi);
        hp.setHoraFin(hf);
        hp.setHorasProg(BigDecimal.valueOf(2));
        hp.setClase(aula);
        hp.setModalidad(Modalidad.PRESENCIAL.name());
        hp.setTipoClase("Teoría Presencial");
        hp.setTipoSalon(TipoSalonClase.TEORIA.name());
        hp.setEsAulaVirtual(aula != null && aula.trim().toUpperCase().startsWith("AV"));
        return hp;
    }

    @Test
    void noDebeDetectarCruceSiNoHaySolapamiento() {
        HorarioPresencial existente = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(8, 0), LocalTime.of(10, 0), "A101");

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(existente));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

        Reprogramacion nueva = new Reprogramacion();
        nueva.setDocenteCodigo("DOC-101");
        nueva.setCurso("Arquitectura de Software");
        nueva.setFecha(LocalDate.of(2026, 9, 7)); // Lunes
        nueva.setHoraInicio(LocalTime.of(10, 0));
        nueva.setHoraFin(LocalTime.of(12, 0));

        assertFalse(cruceHorarioService.existeCruce(nueva));
    }

    @Test
    void debeDetectarCruceDeHorario() {
        HorarioPresencial existente = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(8, 0), LocalTime.of(10, 0), "A101");

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(existente));

        Reprogramacion nueva = new Reprogramacion();
        nueva.setDocenteCodigo("DOC-101");
        nueva.setCurso("Base de Datos Avanzadas");
        nueva.setFecha(LocalDate.of(2026, 9, 7)); // Lunes
        nueva.setHoraInicio(LocalTime.of(9, 0));
        nueva.setHoraFin(LocalTime.of(11, 0));

        assertTrue(cruceHorarioService.existeCruce(nueva));
        assertEquals("Desarrollo Web Integrado", cruceHorarioService.obtenerCursoEnConflicto(nueva).orElse(""));
        assertEquals("No se puede reprogramar: existe un cruce de horario con Desarrollo Web Integrado",
                cruceHorarioService.obtenerMensajeConflicto(nueva).orElse(""));
    }

    @Test
    void noDebeDetectarCruceSiDocenteYEstudiantesEstanLibres() {
        HorarioPresencial horarioDocente = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(8, 0), LocalTime.of(10, 0), "A101");
        HorarioPresencial horarioOtroCursoEst = crearHp(
                "DOC-102", "Sistemas Operativos", "Lunes",
                LocalTime.of(14, 0), LocalTime.of(16, 0), "B204");

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(horarioDocente));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

        Matricula matCursoReprog = new Matricula("EST-201", "Desarrollo Web Integrado");
        Matricula matOtroCurso = new Matricula("EST-201", "Sistemas Operativos");
        when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(matCursoReprog));
        when(matriculaRepository.findByEstudianteCodigo("EST-201"))
                .thenReturn(List.of(matCursoReprog, matOtroCurso));
        when(horarioPresencialRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(horarioDocente));
        when(horarioPresencialRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(horarioOtroCursoEst));
        when(reprogramacionRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(Collections.emptyList());
        when(reprogramacionRepository.findByCurso("Sistemas Operativos")).thenReturn(Collections.emptyList());

        Reprogramacion nueva = new Reprogramacion(
                "DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 10, 19), LocalTime.of(10, 0), LocalTime.of(12, 0));

        assertFalse(cruceHorarioService.existeCruce(nueva));
    }

    @Test
    void debeDetectarCruceConHorarioDeEstudianteMatriculado() {
        HorarioPresencial horarioDocente = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(8, 0), LocalTime.of(10, 0), "A101");
        HorarioPresencial horarioOtroCursoEst = crearHp(
                "DOC-102", "Sistemas Operativos", "Lunes",
                LocalTime.of(14, 0), LocalTime.of(16, 0), "B204");

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(horarioDocente));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

        Matricula matCursoReprog = new Matricula("EST-201", "Desarrollo Web Integrado");
        Matricula matOtroCurso = new Matricula("EST-201", "Sistemas Operativos");
        when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(matCursoReprog));
        when(matriculaRepository.findByEstudianteCodigo("EST-201"))
                .thenReturn(List.of(matCursoReprog, matOtroCurso));
        when(horarioPresencialRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(horarioDocente));
        when(horarioPresencialRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(horarioOtroCursoEst));
        when(reprogramacionRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(Collections.emptyList());

        Reprogramacion nueva = new Reprogramacion(
                "DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 10, 19), LocalTime.of(14, 0), LocalTime.of(16, 0));

        assertTrue(cruceHorarioService.existeCruce(nueva));
        assertEquals("Sistemas Operativos", cruceHorarioService.obtenerCursoEnConflicto(nueva).orElse(""));
        assertEquals(
                "No se puede reprogramar: existe un cruce de horario del estudiante EST-201 con el curso Sistemas Operativos",
                cruceHorarioService.obtenerMensajeConflicto(nueva).orElse(""));
    }

    @Test
    void debeValidarReglasAcademicasDe45MinutosRangoHorarioYAula() {
        HorarioPresencial existente = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");

        // Fuera del horario universitario de lunes a sábado (07:00 - 22:30)
        Reprogramacion fueraRango = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(6, 15), LocalTime.of(7, 45), "B204");
        assertTrue(cruceHorarioService.validarReglasAcademicas(fueraRango)
                .orElse("").contains("07:00 am a 10:30 pm"));

        // Domingos restringidos de 07:00 am a 02:00 pm (14:00)
        Reprogramacion domingoTarde = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 22), LocalTime.of(14, 0), LocalTime.of(15, 30), "B204");
        assertTrue(cruceHorarioService.validarReglasAcademicas(domingoTarde)
                .orElse("").contains("14:00"));

        Reprogramacion domingoMananaValida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 22), LocalTime.of(12, 15), LocalTime.of(13, 45), "B204");
        assertTrue(cruceHorarioService.validarReglasAcademicas(domingoMananaValida).isEmpty());

        // Duración no múltiplo de 45 min (ej. 60 min)
        Reprogramacion duracionInvalida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(10, 0), LocalTime.of(11, 0), "B204");
        assertTrue(cruceHorarioService.validarReglasAcademicas(duracionInvalida)
                .orElse("").contains("45 minutos"));

        // Recuperación consecutiva sin solapamiento es válida
        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(existente));
        Reprogramacion consecutivaValida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 30), LocalTime.of(10, 0), "B204");
        assertTrue(cruceHorarioService.validarReglasAcademicas(consecutivaValida).isEmpty());

        // Salón ocupado en la base presencial en la franja
        HorarioPresencial aulaOcupada = crearHp(
                "DOC-102", "Base de Datos II", "Lunes",
                LocalTime.of(8, 45), LocalTime.of(10, 15), "E201");
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());
        when(horarioPresencialRepository.findByClaseIgnoreCaseAndDiaClaseIgnoreCase("E201", "Lunes"))
                .thenReturn(List.of(aulaOcupada));
        Reprogramacion salonOcupado = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "E201");
        assertTrue(cruceHorarioService.validarReglasAcademicas(salonOcupado)
                .orElse("").contains("salón E201"));

        // Bloque válido de 90 min (2 x 45 min) y aula libre
        Reprogramacion valida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "C302");
        assertTrue(cruceHorarioService.validarReglasAcademicas(valida).isEmpty());
    }

    @Test
    void debeCalcularDisponibilidadPresencialParcial() {
        HorarioPresencial hCurso = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");
        HorarioPresencial hOtro = crearHp(
                "DOC-102", "Sistemas Operativos", "Martes",
                LocalTime.of(14, 0), LocalTime.of(15, 30), "F305");

        when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(
                new Matricula("EST-01", "Desarrollo Web Integrado"),
                new Matricula("EST-02", "Desarrollo Web Integrado"),
                new Matricula("EST-03", "Desarrollo Web Integrado")));
        when(matriculaRepository.findByEstudianteCodigo("EST-01")).thenReturn(List.of(
                new Matricula("EST-01", "Desarrollo Web Integrado"),
                new Matricula("EST-01", "Sistemas Operativos")));
        when(matriculaRepository.findByEstudianteCodigo("EST-02")).thenReturn(List.of(
                new Matricula("EST-02", "Desarrollo Web Integrado")));
        when(matriculaRepository.findByEstudianteCodigo("EST-03")).thenReturn(List.of(
                new Matricula("EST-03", "Desarrollo Web Integrado")));
        when(horarioPresencialRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(hCurso));
        when(horarioPresencialRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(hOtro));
        when(reprogramacionRepository.findByCurso(anyString())).thenReturn(Collections.emptyList());

        LocalDate proximoMartes = LocalDate.now().plusDays(1);
        while (proximoMartes.getDayOfWeek() != DayOfWeek.TUESDAY) {
            proximoMartes = proximoMartes.plusDays(1);
        }

        Reprogramacion candidata = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                proximoMartes, LocalTime.of(14, 0), LocalTime.of(15, 30));

        CruceHorarioService.DisponibilidadPresencial disp = cruceHorarioService
                .calcularDisponibilidadPresencial(candidata);

        assertEquals(3, disp.totalEstudiantes());
        assertEquals(2, disp.disponibles());
        assertEquals(1, disp.conCruce());
        assertEquals(66.7, disp.porcentajeAsistencia());
        assertEquals(List.of("EST-01"), disp.estudiantesConCruce());
    }

    @Test
    void debeRecomendarMayorAl50ManteniendoOpcionesBajasVisibles() {
        HorarioPresencial hCurso = crearHp(
                "DOC-101", "Desarrollo Web Integrado", "Lunes",
                LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");
        LocalDate manana = LocalDate.now().plusDays(1);
        String diaMananaEs = cruceHorarioService.diaEnEspanol(manana.getDayOfWeek());

        HorarioPresencial hOtro = crearHp(
                "DOC-102", "Redes", diaMananaEs,
                LocalTime.of(14, 0), LocalTime.of(15, 30), "B108");

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(hCurso));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

        when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(
                new Matricula("EST-01", "Desarrollo Web Integrado"),
                new Matricula("EST-02", "Desarrollo Web Integrado"),
                new Matricula("EST-03", "Desarrollo Web Integrado")));
        when(matriculaRepository.findByEstudianteCodigo("EST-01")).thenReturn(List.of(
                new Matricula("EST-01", "Desarrollo Web Integrado"),
                new Matricula("EST-01", "Redes")));
        when(matriculaRepository.findByEstudianteCodigo("EST-02")).thenReturn(List.of(
                new Matricula("EST-02", "Desarrollo Web Integrado"),
                new Matricula("EST-02", "Redes")));
        when(matriculaRepository.findByEstudianteCodigo("EST-03")).thenReturn(List.of(
                new Matricula("EST-03", "Desarrollo Web Integrado")));
        when(horarioPresencialRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(hCurso));
        when(horarioPresencialRepository.findByCurso("Redes")).thenReturn(List.of(hOtro));
        when(reprogramacionRepository.findByCurso(anyString())).thenReturn(Collections.emptyList());

        List<CruceHorarioService.OpcionRecuperacion> opciones = cruceHorarioService
                .recomendarOpcionesRecuperacion("DOC-101", "Desarrollo Web Integrado");

        assertFalse(opciones.isEmpty());
        assertTrue(opciones.stream().anyMatch(o -> o.recomendada() && o.porcentajeAsistencia() > 50.0));
        assertTrue(opciones.stream().anyMatch(o -> !o.recomendada() && o.porcentajeAsistencia() <= 50.0));
        assertTrue(opciones.stream()
                .filter(o -> "SUNDAY".equals(o.dia()))
                .allMatch(o -> !LocalTime.parse(o.horaFin()).isAfter(LocalTime.of(14, 0))));
        for (int i = 1; i < opciones.size(); i++) {
            assertTrue(opciones.get(i - 1).porcentajeAsistencia() >= opciones.get(i).porcentajeAsistencia());
        }
        assertTrue(opciones.stream().allMatch(o -> !o.aulaSugerida().startsWith("J")
                && cruceHorarioService.validarFormatoAulaUtp(o.aulaSugerida()).isEmpty()));
    }

    @Test
    void debeValidarTresSedesUtpYAulasSubterraneas() {
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("A101").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("AS101").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("bs102").isEmpty());
        assertEquals("Sede Tacna y Arica", cruceHorarioService.obtenerSedeDeAula("AS101"));
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("AS201").orElse("").contains("piso -1"));
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("BS202").orElse("").contains("piso -1"));

        assertTrue(cruceHorarioService.validarFormatoAulaUtp("C302").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("CS101").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("DS201").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("GS204").isEmpty());
        assertEquals("Sede Parra 1", cruceHorarioService.obtenerSedeDeAula("DS201"));
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("CS301").orElse("").contains("piso -2"));

        assertTrue(cruceHorarioService.validarFormatoAulaUtp("H203").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("HS101").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("HS201").isEmpty());
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("IS202").isEmpty());
        assertEquals("Sede Parra 2", cruceHorarioService.obtenerSedeDeAula("HS201"));
        assertTrue(cruceHorarioService.validarFormatoAulaUtp("IS301").orElse("").contains("piso -2"));

        assertTrue(cruceHorarioService.validarFormatoAulaUtp("J402").orElse("").contains("3 sedes UTP"));

        Reprogramacion tacnaSotano2 = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "AS201");
        assertTrue(cruceHorarioService.validarReglasAcademicas(tacnaSotano2).orElse("").contains("piso -1"));

        Reprogramacion pabellonJ = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "J402");
        assertTrue(cruceHorarioService.validarReglasAcademicas(pabellonJ).orElse("").contains("3 sedes UTP"));

        Reprogramacion sotanoValido = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "HS201");
        assertTrue(cruceHorarioService.validarReglasAcademicas(sotanoValido).isEmpty());

        HorarioPresencial horarioInvalido = crearHp("DOC-101", "Arquitectura de Software",
                "Lunes", LocalTime.of(10, 30), LocalTime.of(12, 0), "BS201");
        assertTrue(cruceHorarioService.validarHorarioRegular(horarioInvalido).orElse("").contains("piso -1"));

        HorarioPresencial horarioJInvalido = crearHp("DOC-101", "Arquitectura de Software",
                "Lunes", LocalTime.of(10, 30), LocalTime.of(12, 0), "J110");
        assertTrue(cruceHorarioService.validarHorarioRegular(horarioJInvalido).orElse("").contains("3 sedes UTP"));

        HorarioPresencial horarioSubValido = crearHp("DOC-101", "Arquitectura de Software",
                "Lunes", LocalTime.of(10, 30), LocalTime.of(12, 0), "DS201");
        assertTrue(cruceHorarioService.validarHorarioRegular(horarioSubValido).isEmpty());
    }

    @Test
    void debeValidarModalidadRemotoYCapacidadPorSalon() {
        assertEquals(Modalidad.PRESENCIAL, Modalidad.fromTexto("PRESENCIAL"));
        assertEquals(Modalidad.REMOTO, Modalidad.fromTexto("REMOTO"));
        assertEquals(Modalidad.SEMIPRESENCIAL, Modalidad.fromTexto("SEMIPRESENCIAL"));
        assertEquals(TipoSalonClase.TEORIA, TipoSalonClase.fromTipoClase("Teoría Presencial"));
        assertEquals(TipoSalonClase.PRACTICA, TipoSalonClase.fromTipoClase("Práctica Virtual"));

        Reprogramacion remota = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 28), LocalTime.of(8, 45), LocalTime.of(10, 15), "VIRTUAL");
        remota.setModalidad("REMOTO");
        assertTrue(cruceHorarioService.validarReglasAcademicas(remota).isEmpty());

        Reprogramacion excedeAforo = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                LocalDate.of(2026, 11, 28), LocalTime.of(8, 45), LocalTime.of(10, 15), "A101");
        excedeAforo.setModalidad("SEMIPRESENCIAL");
        excedeAforo.setCantidadAlumnos(35);
        excedeAforo.setAforoSalon(23);
        String msg = cruceHorarioService.validarReglasAcademicas(excedeAforo).orElse("");
        assertTrue(msg.contains("Capacidad excedida en el salón A101"));
        assertTrue(msg.contains("35"));
        assertTrue(msg.contains("23"));
    }

    @Test
    void debeAutocompletarTipoSesionYRechazarCursoNoAsignadoAlDocente() {
        HorarioPresencial sesionPractica = crearHp("DOC-101", "QUIMICA GENERAL",
                "Miercoles", LocalTime.of(10, 30), LocalTime.of(12, 0), "C204");
        sesionPractica.setId(501L);
        sesionPractica.setCodCurso("019164");
        sesionPractica.setSeccion("3009");
        sesionPractica.setModalidad("PRESENCIAL");
        sesionPractica.setTipoClase("Práctica Presencial");
        sesionPractica.setInscritos(22);
        sesionPractica.setAforo(23);

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(sesionPractica));

        Reprogramacion auto = new Reprogramacion();
        auto.setDocenteCodigo("DOC-101");
        auto.setHorarioOrigenId(501L);
        auto.setFecha(LocalDate.of(2026, 11, 28));
        auto.setHoraInicio(LocalTime.of(8, 45));
        auto.setHoraFin(LocalTime.of(10, 15));

        assertTrue(cruceHorarioService.autocompletarYValidarOrigenDocente(auto).isEmpty());
        assertEquals("QUIMICA GENERAL", auto.getCurso());
        assertEquals("019164", auto.getCodCurso());
        assertEquals("3009", auto.getSeccion());
        assertEquals("PRACTICA", auto.getTipoSalon());
        assertEquals("Práctica Presencial", auto.getTipoClase());
        assertEquals(22, auto.getCantidadAlumnos());

        Reprogramacion noAsignado = new Reprogramacion("DOC-101", "CURSO INVENTADO",
                LocalDate.of(2026, 11, 28), LocalTime.of(8, 45), LocalTime.of(10, 15));
        String err = cruceHorarioService.autocompletarYValidarOrigenDocente(noAsignado).orElse("");
        assertTrue(err.contains("no tiene asignado el curso CURSO INVENTADO"));
    }

    @Test
    void debeReconocerSoloAulasAVComoClasesVirtuales() {
        HorarioPresencial sesionAV = crearHp("DOC-101", "ECONOMIA GENERAL",
                "Martes", LocalTime.of(19, 15), LocalTime.of(20, 45), "AV063");
        sesionAV.setId(777L);
        sesionAV.setModalidad("REMOTO");
        sesionAV.setTipoClase("Práctica Remoto");

        assertTrue(sesionAV.getEsAulaVirtual());
        assertEquals("Aula Virtual", sesionAV.getEntornoClase());
        assertTrue(cruceHorarioService.esCodigoAulaVirtual("AV063"));
        assertTrue(cruceHorarioService.esCodigoAulaVirtual("AV254"));
        assertFalse(cruceHorarioService.esCodigoAulaVirtual("A0000"));
        assertFalse(cruceHorarioService.esCodigoAulaVirtual("TV01"));
        assertFalse(cruceHorarioService.esCodigoAulaVirtual("A0102"));

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-101")).thenReturn(List.of(sesionAV));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

        Reprogramacion reprogVirtual = new Reprogramacion();
        reprogVirtual.setDocenteCodigo("DOC-101");
        reprogVirtual.setHorarioOrigenId(777L);
        reprogVirtual.setFecha(LocalDate.of(2026, 11, 28));
        reprogVirtual.setHoraInicio(LocalTime.of(10, 30));
        reprogVirtual.setHoraFin(LocalTime.of(12, 0));
        reprogVirtual.setAula("AV254");

        assertTrue(cruceHorarioService.autocompletarYValidarOrigenDocente(reprogVirtual).isEmpty());
        assertTrue(reprogVirtual.getEsAulaVirtual());
        assertEquals("Aula Virtual", reprogVirtual.getEntornoClase());
        assertTrue(cruceHorarioService.validarReglasAcademicas(reprogVirtual).isEmpty());
    }

    @Test
    void debeValidarLimitesHorasPorTipoContratoDocente() {
        assertTrue(cruceHorarioService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_PARCIAL, 28.0).isEmpty());
        assertTrue(cruceHorarioService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_PARCIAL, 30.0)
                .orElse("").contains("28"));

        assertTrue(cruceHorarioService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 35.0).isEmpty());
        assertTrue(cruceHorarioService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 30.0)
                .orElse("").contains("33"));
        assertTrue(cruceHorarioService.validarLimiteHorasContrato(TipoContratoDocente.TIEMPO_COMPLETO, 40.0)
                .orElse("").contains("38"));
    }

    @Test
    void debeDeduplicarSesionesDocentePorCursoSeccionDiaHoraInicioHoraFin() {
        // Dos registros en horarios_presenciales con distinto salón pero misma sesión (curso|seccion|dia|hi|hf)
        HorarioPresencial s1 = crearHp("DOC-999", "CALCULO I", "Lunes", LocalTime.of(8, 0), LocalTime.of(9, 30), "A101");
        s1.setSeccion("2001");
        s1.setHorasProg(BigDecimal.valueOf(2));

        HorarioPresencial s1Dup = crearHp("DOC-999", "CALCULO I", "Lunes", LocalTime.of(8, 0), LocalTime.of(9, 30), "A102");
        s1Dup.setSeccion("2001");
        s1Dup.setHorasProg(BigDecimal.valueOf(2));

        // Misma hora de inicio pero distinta hora de fin -> NO debe deduplicarse
        HorarioPresencial s2 = crearHp("DOC-999", "CALCULO I", "Lunes", LocalTime.of(8, 0), LocalTime.of(10, 15), "A103");
        s2.setSeccion("2001");
        s2.setHorasProg(BigDecimal.valueOf(3));

        when(horarioPresencialRepository.findByCodDocenteIgnoreCase("DOC-999"))
                .thenReturn(List.of(s1, s1Dup, s2));
        when(reprogramacionRepository.findByDocenteCodigo("DOC-999")).thenReturn(Collections.emptyList());

        List<HorarioPresencial> carga = cruceHorarioService.obtenerCargaRegularDocente("DOC-999");
        assertEquals(2, carga.size());

        CruceHorarioService.ResumenCargaDocente resumen = cruceHorarioService.calcularResumenCargaDocente("DOC-999");
        assertEquals(5.0, resumen.horasRegularesSemana());
    }

    @Test
    void debeCalcularAsistenciaEstimadaPorCursoYSeccion() {
        Matricula m1 = new Matricula("U25000001", "QUIMICA");
        m1.setCodCurso("019164");
        m1.setSeccion("3009");
        Matricula m2 = new Matricula("U25000002", "QUIMICA");
        m2.setCodCurso("019164");
        m2.setSeccion("3009");
        Matricula mOtro = new Matricula("U25000001", "CALCULO I");
        mOtro.setCodCurso("011111");

        HorarioPresencial hOtro = crearHp("DOC-200", "CALCULO I",
                "Martes", LocalTime.of(10, 30), LocalTime.of(12, 0), "A101");
        hOtro.setCodCurso("011111");

        when(matriculaRepository.findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc("019164", "3009"))
                .thenReturn(List.of(m1, m2));
        when(horarioPresencialRepository.findByDiaClaseIgnoreCase("Martes")).thenReturn(List.of(hOtro));
        when(matriculaRepository.findByEstudianteCodigo("U25000001")).thenReturn(List.of(m1, mOtro));
        when(matriculaRepository.findByEstudianteCodigo("U25000002")).thenReturn(List.of(m2));

        CruceHorarioService.DisponibilidadPresencial est = cruceHorarioService.calcularAsistenciaEstimada(
                "019164", "3009", "QUIMICA",
                LocalDate.of(2026, 12, 1), // Martes
                LocalTime.of(10, 30), LocalTime.of(12, 0));

        assertEquals(2, est.totalEstudiantes());
        assertEquals(1, est.disponibles());
        assertEquals(1, est.conCruce());
        assertEquals(50.0, est.porcentajeAsistencia());
    }
}
