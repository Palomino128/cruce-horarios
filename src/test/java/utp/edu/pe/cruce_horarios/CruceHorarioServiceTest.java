package utp.edu.pe.cruce_horarios;

import utp.edu.pe.cruce_horarios.model.entity.Horario;
import utp.edu.pe.cruce_horarios.model.entity.Matricula;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.repository.HorarioRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.CruceHorarioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
        private HorarioRepository horarioRepository;

        @Mock
        private ReprogramacionRepository reprogramacionRepository;

        @Mock
        private MatriculaRepository matriculaRepository;

        @InjectMocks
        private CruceHorarioService cruceHorarioService;

        @Test
        void noDebeDetectarCruceSiNoHaySolapamiento() {
                // Escenario PU-02: Nueva franja no se solapa con el horario regular ni con
                // reprogramaciones previas
                Horario existente = new Horario();
                existente.setDocenteCodigo("DOC-101");
                existente.setCurso("Desarrollo Web Integrado");
                existente.setDia(DayOfWeek.MONDAY);
                existente.setHoraInicio(LocalTime.of(8, 0));
                existente.setHoraFin(LocalTime.of(10, 0));

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(existente));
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
                // Escenario PU-03: Nueva franja se solapa con una clase de su horario regular
                Horario existente = new Horario();
                existente.setDocenteCodigo("DOC-101");
                existente.setCurso("Desarrollo Web Integrado");
                existente.setDia(DayOfWeek.MONDAY);
                existente.setHoraInicio(LocalTime.of(8, 0));
                existente.setHoraFin(LocalTime.of(10, 0));

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(existente));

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
                // Escenario PU-04: Reprogramación libre para el docente y libre para los
                // estudiantes matriculados
                Horario horarioDocente = new Horario("DOC-101", "Desarrollo Web Integrado",
                                DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0));
                Horario horarioOtroCursoEst = new Horario("DOC-102", "Sistemas Operativos",
                                DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0));

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(horarioDocente));
                when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

                Matricula matCursoReprog = new Matricula("EST-201", "Desarrollo Web Integrado");
                Matricula matOtroCurso = new Matricula("EST-201", "Sistemas Operativos");
                when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(matCursoReprog));
                when(matriculaRepository.findByEstudianteCodigo("EST-201"))
                                .thenReturn(List.of(matCursoReprog, matOtroCurso));
                when(horarioRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(horarioDocente));
                when(horarioRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(horarioOtroCursoEst));
                when(reprogramacionRepository.findByCurso("Desarrollo Web Integrado"))
                                .thenReturn(Collections.emptyList());
                when(reprogramacionRepository.findByCurso("Sistemas Operativos")).thenReturn(Collections.emptyList());

                Reprogramacion nueva = new Reprogramacion(
                                "DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 10, 19), LocalTime.of(10, 0), LocalTime.of(12, 0));

                assertFalse(cruceHorarioService.existeCruce(nueva));
        }

        @Test
        void debeDetectarCruceConHorarioDeEstudianteMatriculado() {
                // Escenario PU-05: Libre para el docente pero se solapa con otra clase de un
                // estudiante matriculado
                Horario horarioDocente = new Horario("DOC-101", "Desarrollo Web Integrado",
                                DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0));
                Horario horarioOtroCursoEst = new Horario("DOC-102", "Sistemas Operativos",
                                DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0));

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(horarioDocente));
                when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());

                Matricula matCursoReprog = new Matricula("EST-201", "Desarrollo Web Integrado");
                Matricula matOtroCurso = new Matricula("EST-201", "Sistemas Operativos");
                when(matriculaRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(matCursoReprog));
                when(matriculaRepository.findByEstudianteCodigo("EST-201"))
                                .thenReturn(List.of(matCursoReprog, matOtroCurso));
                when(horarioRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(horarioDocente));
                when(horarioRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(horarioOtroCursoEst));
                when(reprogramacionRepository.findByCurso("Desarrollo Web Integrado"))
                                .thenReturn(Collections.emptyList());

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
        void debeValidarReglasAcademicasDe45MinutosRangoHorarioTrasladoYAula() {
                Horario existente = new Horario("DOC-101", "Desarrollo Web Integrado",
                                DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");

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

                // Sin restricción de 15 min de separación: recuperación consecutiva sin solapamiento es válida
                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(existente));
                Reprogramacion consecutivaValida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 30), LocalTime.of(10, 0), "B204");
                assertTrue(cruceHorarioService.validarReglasAcademicas(consecutivaValida).isEmpty());

                // Salón ocupado en la franja
                Horario aulaOcupada = new Horario("DOC-102", "Base de Datos II",
                                DayOfWeek.MONDAY, LocalTime.of(8, 45), LocalTime.of(10, 15), "E201");
                when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());
                when(horarioRepository.findAll()).thenReturn(List.of(existente, aulaOcupada));
                Reprogramacion salonOcupado = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "E201");
                assertTrue(cruceHorarioService.validarReglasAcademicas(salonOcupado)
                                .orElse("").contains("salón E201"));

                // Bloque válido de 90 min (2 x 45 min) con >= 15 min de traslado y aula libre
                Reprogramacion valida = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "C302");
                assertTrue(cruceHorarioService.validarReglasAcademicas(valida).isEmpty());
        }

        @Test
        void debeCalcularDisponibilidadPresencialParcial() {
                Horario hCurso = new Horario("DOC-101", "Desarrollo Web Integrado",
                                DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");
                Horario hOtro = new Horario("DOC-102", "Sistemas Operativos",
                                DayOfWeek.TUESDAY, LocalTime.of(14, 0), LocalTime.of(15, 30), "F305");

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
                when(horarioRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(hCurso));
                when(horarioRepository.findByCurso("Sistemas Operativos")).thenReturn(List.of(hOtro));
                when(reprogramacionRepository.findByCurso(anyString())).thenReturn(Collections.emptyList());

                // Buscar próximo martes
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
                Horario hCurso = new Horario("DOC-101", "Desarrollo Web Integrado",
                                DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(8, 30), "A101");
                LocalDate manana = LocalDate.now().plusDays(1);
                DayOfWeek diaManana = manana.getDayOfWeek();

                // Dos estudiantes de 3 tienen otro curso mañana 14:00-15:30 => 33.3% (<= 50%,
                // recomendada=false)
                Horario hOtro = new Horario("DOC-102", "Redes", diaManana, LocalTime.of(14, 0), LocalTime.of(15, 30),
                                "B108");

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(hCurso));
                when(reprogramacionRepository.findByDocenteCodigo("DOC-101")).thenReturn(Collections.emptyList());
                when(horarioRepository.findAll()).thenReturn(List.of(hCurso, hOtro));
                when(reprogramacionRepository.findAll()).thenReturn(Collections.emptyList());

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
                when(horarioRepository.findByCurso("Desarrollo Web Integrado")).thenReturn(List.of(hCurso));
                when(horarioRepository.findByCurso("Redes")).thenReturn(List.of(hOtro));
                when(reprogramacionRepository.findByCurso(anyString())).thenReturn(Collections.emptyList());

                List<CruceHorarioService.OpcionRecuperacion> opciones = cruceHorarioService
                                .recomendarOpcionesRecuperacion("DOC-101", "Desarrollo Web Integrado");

                assertFalse(opciones.isEmpty());
                assertTrue(opciones.stream().anyMatch(o -> o.recomendada() && o.porcentajeAsistencia() > 50.0));
                assertTrue(opciones.stream().anyMatch(o -> !o.recomendada() && o.porcentajeAsistencia() <= 50.0));
                // Ningún domingo puede pasar de las 14:00
                assertTrue(opciones.stream()
                                .filter(o -> "SUNDAY".equals(o.dia()))
                                .allMatch(o -> !LocalTime.parse(o.horaFin()).isAfter(LocalTime.of(14, 0))));
                // Ordenadas descendentemente por porcentaje de asistencia
                for (int i = 1; i < opciones.size(); i++) {
                        assertTrue(opciones.get(i - 1).porcentajeAsistencia() >= opciones.get(i)
                                        .porcentajeAsistencia());
                }
                // Ninguna opción debe sugerir pabellón J y todas deben cumplir el formato de
                // las 3 sedes UTP
                assertTrue(opciones.stream().allMatch(o -> !o.aulaSugerida().startsWith("J")
                                && cruceHorarioService.validarFormatoAulaUtp(o.aulaSugerida()).isEmpty()));
        }

        @Test
        void debeValidarTresSedesUtpYAulasSubterraneas() {
                // Sede Tacna y Arica: pabellones A y B, piso regular o sótano hasta -1 (ej.
                // AS101, BS102)
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("A101").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("AS101").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("bs102").isEmpty());
                assertEquals("Sede Tacna y Arica", cruceHorarioService.obtenerSedeDeAula("AS101"));
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("AS201").orElse("").contains("piso -1"));
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("BS202").orElse("").contains("piso -1"));

                // Sede Parra 1: pabellones C-G, piso regular o sótano hasta -2
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("C302").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("CS101").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("DS201").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("GS204").isEmpty());
                assertEquals("Sede Parra 1", cruceHorarioService.obtenerSedeDeAula("DS201"));
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("CS301").orElse("").contains("piso -2"));

                // Sede Parra 2: pabellones H-I, piso regular o sótano hasta -2
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("H203").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("HS101").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("HS201").isEmpty());
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("IS202").isEmpty());
                assertEquals("Sede Parra 2", cruceHorarioService.obtenerSedeDeAula("HS201"));
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("IS301").orElse("").contains("piso -2"));

                // Pabellón J no existe en ninguna de las 3 sedes
                assertTrue(cruceHorarioService.validarFormatoAulaUtp("J402").orElse("").contains("3 sedes UTP"));

                // Integración con validarReglasAcademicas y validarHorarioRegular
                Reprogramacion tacnaSotano2 = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "AS201");
                assertTrue(cruceHorarioService.validarReglasAcademicas(tacnaSotano2).orElse("").contains("piso -1"));

                Reprogramacion pabellonJ = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "J402");
                assertTrue(cruceHorarioService.validarReglasAcademicas(pabellonJ).orElse("").contains("3 sedes UTP"));

                Reprogramacion sotanoValido = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 23), LocalTime.of(8, 45), LocalTime.of(10, 15), "HS201");
                assertTrue(cruceHorarioService.validarReglasAcademicas(sotanoValido).isEmpty());

                Horario horarioInvalido = new Horario("DOC-101", "Arquitectura de Software",
                                DayOfWeek.MONDAY, LocalTime.of(10, 30), LocalTime.of(12, 0), "BS201");
                assertTrue(cruceHorarioService.validarHorarioRegular(horarioInvalido).orElse("").contains("piso -1"));

                Horario horarioJInvalido = new Horario("DOC-101", "Arquitectura de Software",
                                DayOfWeek.MONDAY, LocalTime.of(10, 30), LocalTime.of(12, 0), "J110");
                assertTrue(cruceHorarioService.validarHorarioRegular(horarioJInvalido).orElse("")
                                .contains("3 sedes UTP"));

                Horario horarioSubValido = new Horario("DOC-101", "Arquitectura de Software",
                                DayOfWeek.MONDAY, LocalTime.of(10, 30), LocalTime.of(12, 0), "DS201");
                assertTrue(cruceHorarioService.validarHorarioRegular(horarioSubValido).isEmpty());
        }

        @Test
        void debeValidarModalidadRemotoYCapacidadPorSalon() {
                assertEquals(utp.edu.pe.cruce_horarios.model.enums.Modalidad.PRESENCIAL,
                                utp.edu.pe.cruce_horarios.model.enums.Modalidad.fromTexto("PRESENCIAL"));
                assertEquals(utp.edu.pe.cruce_horarios.model.enums.Modalidad.REMOTO,
                                utp.edu.pe.cruce_horarios.model.enums.Modalidad.fromTexto("REMOTO"));
                assertEquals(utp.edu.pe.cruce_horarios.model.enums.Modalidad.SEMIPRESENCIAL,
                                utp.edu.pe.cruce_horarios.model.enums.Modalidad.fromTexto("SEMIPRESENCIAL"));
                assertEquals(utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase.TEORIA,
                                utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase.fromTipoClase("Teoría Presencial"));
                assertEquals(utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase.PRACTICA,
                                utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase.fromTipoClase("Práctica Virtual"));

                // Modalidad REMOTO no bloquea por salón físico
                Reprogramacion remota = new Reprogramacion("DOC-101", "Desarrollo Web Integrado",
                                LocalDate.of(2026, 11, 28), LocalTime.of(8, 45), LocalTime.of(10, 15), "VIRTUAL");
                remota.setModalidad("REMOTO");
                assertTrue(cruceHorarioService.validarReglasAcademicas(remota).isEmpty());

                // Modalidad PRESENCIAL/SEMIPRESENCIAL rechaza si INSCRITOS > AFORO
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
                Horario sesionPractica = new Horario("DOC-101", "QUIMICA GENERAL",
                                DayOfWeek.WEDNESDAY, LocalTime.of(10, 30), LocalTime.of(12, 0), "C204");
                sesionPractica.setId(501L);
                sesionPractica.setCodCurso("019164");
                sesionPractica.setSeccion("3009");
                sesionPractica.setModalidad("PRESENCIAL");
                sesionPractica.setTipoClase("Práctica Presencial");
                sesionPractica.setInscritos(22);
                sesionPractica.setAforo(23);

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(sesionPractica));

                // Caso 1: Selección por horarioOrigenId autocompleta curso, sección, tipo PRACTICA e inscritos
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

                // Caso 2: Curso que no pertenece a la carga regular del docente -> 400
                Reprogramacion noAsignado = new Reprogramacion("DOC-101", "CURSO INVENTADO",
                                LocalDate.of(2026, 11, 28), LocalTime.of(8, 45), LocalTime.of(10, 15));
                String err = cruceHorarioService.autocompletarYValidarOrigenDocente(noAsignado).orElse("");
                assertTrue(err.contains("no tiene asignado el curso CURSO INVENTADO"));
        }

        @Test
        void debeReconocerAulasAVComoClasesVirtuales() {
                Horario sesionAV = new Horario("DOC-101", "ECONOMIA GENERAL",
                                DayOfWeek.TUESDAY, LocalTime.of(19, 15), LocalTime.of(20, 45), "AV063");
                sesionAV.setId(777L);
                sesionAV.setModalidad("REMOTO");
                sesionAV.setTipoClase("Práctica Remoto");

                assertTrue(sesionAV.getEsAulaVirtual());
                assertEquals("Aula Virtual", sesionAV.getEntornoClase());
                assertTrue(cruceHorarioService.esCodigoAulaVirtual("AV063"));
                assertTrue(cruceHorarioService.esCodigoAulaVirtual("AV254"));
                assertFalse(cruceHorarioService.esCodigoAulaVirtual("A0102"));

                when(horarioRepository.findByDocenteCodigo("DOC-101")).thenReturn(List.of(sesionAV));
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
                // Tiempo Parcial: 0 a 28 hrs
                assertTrue(cruceHorarioService.validarLimiteHorasContrato(
                                utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente.TIEMPO_PARCIAL, 28.0).isEmpty());
                assertTrue(cruceHorarioService.validarLimiteHorasContrato(
                                utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente.TIEMPO_PARCIAL, 30.0)
                                .orElse("").contains("28"));

                // Tiempo Completo: rango obligatorio 33 a 38 hrs
                assertTrue(cruceHorarioService.validarLimiteHorasContrato(
                                utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente.TIEMPO_COMPLETO, 35.0).isEmpty());
                assertTrue(cruceHorarioService.validarLimiteHorasContrato(
                                utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente.TIEMPO_COMPLETO, 30.0)
                                .orElse("").contains("33"));
                assertTrue(cruceHorarioService.validarLimiteHorasContrato(
                                utp.edu.pe.cruce_horarios.model.enums.TipoContratoDocente.TIEMPO_COMPLETO, 40.0)
                                .orElse("").contains("38"));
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

                Horario hOtro = new Horario("DOC-200", "CALCULO I",
                                DayOfWeek.TUESDAY, LocalTime.of(10, 30), LocalTime.of(12, 0), "A101");
                hOtro.setCodCurso("011111");

                when(matriculaRepository.findByCodCursoIgnoreCaseAndSeccionIgnoreCaseOrderByEstudianteNombreCompletoAsc("019164", "3009"))
                                .thenReturn(List.of(m1, m2));
                when(horarioRepository.findAll()).thenReturn(List.of(hOtro));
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
