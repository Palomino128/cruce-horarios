package utp.edu.pe.cruce_horarios.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;
import utp.edu.pe.cruce_horarios.model.entity.Horario;
import utp.edu.pe.cruce_horarios.model.entity.Reprogramacion;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.repository.ReprogramacionRepository;
import utp.edu.pe.cruce_horarios.service.NeonSyncService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Time;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final int BATCH_SIZE = 2000;

    private final JdbcTemplate jdbcTemplate;
    private final CoordinadorRepository coordinadorRepository;
    private final DocenteRepository docenteRepository;
    private final EstudianteRepository estudianteRepository;
    private final HorarioRepository horarioRepository;
    private final HorarioPresencialRepository horarioPresencialRepository;
    private final MatriculaRepository matriculaRepository;
    private final ReprogramacionRepository reprogramacionRepository;
    private final NeonSyncService neonSyncService;

    @Autowired
    public DataSeeder(JdbcTemplate jdbcTemplate,
                      CoordinadorRepository coordinadorRepository,
                      DocenteRepository docenteRepository,
                      EstudianteRepository estudianteRepository,
                      HorarioRepository horarioRepository,
                      HorarioPresencialRepository horarioPresencialRepository,
                      MatriculaRepository matriculaRepository,
                      ReprogramacionRepository reprogramacionRepository,
                      @Autowired(required = false) NeonSyncService neonSyncService) {
        this.jdbcTemplate = jdbcTemplate;
        this.coordinadorRepository = coordinadorRepository;
        this.docenteRepository = docenteRepository;
        this.estudianteRepository = estudianteRepository;
        this.horarioRepository = horarioRepository;
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.matriculaRepository = matriculaRepository;
        this.reprogramacionRepository = reprogramacionRepository;
        this.neonSyncService = neonSyncService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (coordinadorRepository.count() < 31) {
            ClassPathResource csvCoord = new ClassPathResource("data/coordinadores.csv");
            if (csvCoord.exists()) {
                List<String[]> rows = leerFilasCsv("data/coordinadores.csv");
                jdbcTemplate.execute("DELETE FROM coordinadores");
                batchInsert(
                        "INSERT INTO coordinadores (codigo, nombre_completo, correo, carrera) VALUES (?, ?, ?, ?)",
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3]}
                );
                log.info("Sembrados {} coordinadores (1 por carrera).", rows.size());
            }
        }

        if (docenteRepository.count() < 350) {
            ClassPathResource csvDoc = new ClassPathResource("data/docentes.csv");
            if (csvDoc.exists()) {
                List<String[]> rows = leerFilasCsv("data/docentes.csv");
                jdbcTemplate.execute("DELETE FROM docentes");
                batchInsert(
                        "INSERT INTO docentes (codigo, nombres, apellidos, nombre_completo) VALUES (?, ?, ?, ?)",
                        rows,
                        cols -> new Object[]{
                                cols[0],
                                cols[1],
                                cols[2],
                                cols.length > 3 && !cols[3].isBlank() ? cols[3] : (cols[1] + " " + cols[2]).trim()
                        }
                );
                log.info("Sembrados {} docentes con nombres únicos.", rows.size());
            }
        }

        if (estudianteRepository.count() < 30000) {
            ClassPathResource csvEst = new ClassPathResource("data/estudiantes_presenciales.csv");
            if (csvEst.exists()) {
                List<String[]> rows = leerFilasCsv("data/estudiantes_presenciales.csv");
                jdbcTemplate.execute("DELETE FROM estudiantes");
                batchInsert(
                        "INSERT INTO estudiantes (codigo, nombres, apellidos, nombre_completo, carrera) VALUES (?, ?, ?, ?, ?)",
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3], cols.length > 4 ? cols[4] : null}
                );
                log.info("Sembrados {} estudiantes 100% únicos en la universidad.", rows.size());
            }
        }

        if (horarioRepository.count() == 0) {
            List<String[]> hRows = leerFilasCsv("data/horarios.csv");
            List<Coordinador> coords = coordinadorRepository.findAllByOrderByCodigoAsc();
            Coordinador coordSistemas = coords.stream()
                    .filter(c -> c.getCarrera() != null && c.getCarrera().toUpperCase().contains("SISTEMAS"))
                    .findFirst()
                    .orElse(coords.isEmpty() ? null : coords.get(0));

            List<Horario> horarios = new ArrayList<>(hRows.size());
            for (int idx = 0; idx < hRows.size(); idx++) {
                String[] cols = hRows.get(idx);
                Horario h = new Horario(cols[0], cols[1], DayOfWeek.valueOf(cols[2]),
                        LocalTime.parse(cols[3]), LocalTime.parse(cols[4]), cols[5]);
                String cursoLower = h.getCurso() == null ? "" : h.getCurso().toLowerCase();
                boolean esPractica = cursoLower.contains("taller") || cursoLower.contains("laboratorio")
                        || cursoLower.contains("práctica") || cursoLower.contains("practica")
                        || cursoLower.contains("proyecto") || idx % 4 == 3;
                if (idx % 9 == 7) {
                    h.setModalidad("REMOTO");
                    h.setTipoClase(esPractica ? "Práctica Remoto" : "Teoría Remoto");
                } else if (idx % 11 == 5) {
                    h.setModalidad("SEMIPRESENCIAL");
                    h.setTipoClase(esPractica ? "Práctica Presencial" : "Teoría Presencial");
                } else {
                    h.setModalidad("PRESENCIAL");
                    h.setTipoClase(esPractica ? "Práctica Presencial" : "Teoría Presencial");
                }
                if (coordSistemas != null) {
                    h.setCarrera(coordSistemas.getCarrera());
                    h.setCoordinadorCodigo(coordSistemas.getCodigo());
                    h.setCoordinadorNombre(coordSistemas.getNombreCompleto());
                }
                int aforo = (h.getAula() != null && h.getAula().length() >= 3 && h.getAula().charAt(1) == 'S') ? 35 : 40;
                h.setInscritos(25);
                h.setAforo(aforo);
                horarios.add(h);
            }
            horarioRepository.saveAll(horarios);
        }

        if (horarioPresencialRepository.count() < 10000) {
            ClassPathResource csvPresencial = new ClassPathResource("data/horarios_presenciales.csv");
            if (csvPresencial.exists()) {
                List<String[]> rows = leerFilasCsv("data/horarios_presenciales.csv");
                jdbcTemplate.execute("DELETE FROM horarios_presenciales");
                boolean tieneCoordCod = !rows.isEmpty() && rows.get(0).length >= 20;
                batchInsert(
                        """
                        INSERT INTO horarios_presenciales
                        (coordinador_codigo, coordinador_curso, cod_docente, nom_docente, cod_curso, curso,
                         catalogo, ciclo, seccion, carrera, modalidad, tipo_clase, tipo_salon, aforo,
                         inscritos, grado, dia_clase, hora_inicio, hora_fin, horas_prog, clase, es_aula_virtual, tiempo_traslado_min)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        rows,
                        cols -> {
                            int o = tieneCoordCod ? 1 : 0;
                            String claseLimpia = val(cols, 18 + o);
                            String claseUp = claseLimpia == null ? "" : claseLimpia.trim().toUpperCase();
                            boolean esVirtual = claseUp.startsWith("AV") || "A0000".equals(claseUp) || claseUp.startsWith("TV");
                            String modalidadVal = val(cols, 9 + o);
                            if (esVirtual && (modalidadVal == null || !modalidadVal.toUpperCase().contains("SEMI"))) {
                                modalidadVal = "REMOTO";
                            }
                            String tipoClase = val(cols, 10 + o);
                            if (esVirtual && (tipoClase == null || tipoClase.isBlank())) {
                                tipoClase = "Clase Virtual";
                            }
                            String tipoSalon = TipoSalonClase.fromTipoClase(tipoClase).name();
                            String hi = val(cols, 15 + o);
                            String hf = val(cols, 16 + o);
                            String hp = val(cols, 17 + o);
                            return new Object[]{
                                    tieneCoordCod ? val(cols, 0) : null,
                                    val(cols, 0 + o),
                                    val(cols, 1 + o),
                                    val(cols, 2 + o),
                                    val(cols, 3 + o),
                                    val(cols, 4 + o),
                                    val(cols, 5 + o),
                                    val(cols, 6 + o),
                                    val(cols, 7 + o),
                                    val(cols, 8 + o),
                                    modalidadVal,
                                    tipoClase,
                                    tipoSalon,
                                    parseInt(val(cols, 11 + o)),
                                    parseInt(val(cols, 12 + o)),
                                    val(cols, 13 + o),
                                    val(cols, 14 + o),
                                    hi == null ? null : Time.valueOf(hi.length() == 5 ? hi + ":00" : hi),
                                    hf == null ? null : Time.valueOf(hf.length() == 5 ? hf + ":00" : hf),
                                    hp == null ? null : new BigDecimal(hp),
                                    claseLimpia,
                                    esVirtual,
                                    15
                            };
                        }
                );
                log.info("Base presencial sembrada: {} registros (todas las modalidades + docentes + coordinadores).", rows.size());

                // Actualizar tipo_contrato de cada docente según sus horas semanales regulares (<=28h TP; >28h TC)
                jdbcTemplate.execute("""
                        UPDATE docentes d
                        SET tipo_contrato = CASE
                            WHEN COALESCE((
                                SELECT SUM(COALESCE(hp.horas_prog, 2))
                                FROM horarios_presenciales hp
                                WHERE UPPER(hp.cod_docente) = UPPER(d.codigo)
                            ), 0) > 28 THEN 'TIEMPO_COMPLETO'
                            ELSE 'TIEMPO_PARCIAL'
                        END
                        """);
            }
        }

        if (matriculaRepository.count() < 100000) {
            ClassPathResource csvMat = new ClassPathResource("data/matriculas_presenciales.csv");
            if (csvMat.exists()) {
                List<String[]> rows = leerFilasCsv("data/matriculas_presenciales.csv");
                jdbcTemplate.execute("DELETE FROM matriculas");
                batchInsert(
                        """
                        INSERT INTO matriculas
                        (estudiante_codigo, estudiante_nombre_completo, cod_curso, curso, seccion, carrera)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """,
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3], cols[4], cols[5]}
                );

                // También agregar matrículas base de los 102 cursos regulares sin duplicar (estudiante_codigo, cod_curso)
                ClassPathResource csvLegacyMat = new ClassPathResource("data/matriculas.csv");
                if (csvLegacyMat.exists()) {
                    Set<String> paresExistentes = new HashSet<>(rows.size() * 2);
                    for (String[] r : rows) {
                        paresExistentes.add(r[0] + "|" + r[2]);
                    }
                    Map<String, String> nombresPorEst = new HashMap<>();
                    for (String[] r : rows) {
                        nombresPorEst.putIfAbsent(r[0], r[1]);
                    }
                    List<String[]> legacy = leerFilasCsv("data/matriculas.csv");
                    List<String[]> legacyValidas = new ArrayList<>();
                    for (String[] l : legacy) {
                        if (l.length >= 2 && paresExistentes.add(l[0] + "|" + l[1])) {
                            legacyValidas.add(new String[]{
                                    l[0],
                                    nombresPorEst.getOrDefault(l[0], l[0]),
                                    l[1],
                                    l[1],
                                    "REG",
                                    "ING. DE SISTEMAS E INFORMÁTICA"
                            });
                        }
                    }
                    batchInsert(
                            """
                            INSERT INTO matriculas
                            (estudiante_codigo, estudiante_nombre_completo, cod_curso, curso, seccion, carrera)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """,
                            legacyValidas,
                            cols -> new Object[]{cols[0], cols[1], cols[2], cols[3], cols[4], cols[5]}
                    );
                }
                log.info("Matrículas sembradas en lote: {} registros presenciales.", rows.size());
            }
        }

        if (neonSyncService != null && neonSyncService.estaConfigurado() && reprogramacionRepository.count() == 0) {
            List<Reprogramacion> remotas = neonSyncService.cargarReprogramacionesDesdeNeon();
            if (!remotas.isEmpty()) {
                reprogramacionRepository.saveAll(remotas);
                log.info("Sincronizadas {} reprogramaciones guardadas desde Neon PostgreSQL.", remotas.size());
            }
        }
    }

    private interface RowMapperFn {
        Object[] map(String[] cols);
    }

    private void batchInsert(String sql, List<String[]> rows, RowMapperFn mapper) {
        for (int start = 0; start < rows.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, rows.size());
            List<Object[]> batchArgs = new ArrayList<>(end - start);
            for (int i = start; i < end; i++) {
                batchArgs.add(mapper.map(rows.get(i)));
            }
            jdbcTemplate.batchUpdate(sql, batchArgs);
        }
    }

    private List<String[]> leerFilasCsv(String rutaClasspath) {
        ClassPathResource resource = new ClassPathResource(rutaClasspath);
        List<String[]> lista = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            boolean esCabecera = true;
            while ((linea = reader.readLine()) != null) {
                String limpia = linea.trim();
                if (limpia.isEmpty()) continue;
                if (esCabecera) {
                    esCabecera = false;
                    continue;
                }
                lista.add(limpia.split(";", -1));
            }
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer el recurso CSV: " + rutaClasspath, ex);
        }
        return lista;
    }

    private String val(String[] cols, int idx) {
        if (cols == null || idx >= cols.length || cols[idx] == null) return null;
        String t = cols[idx].trim();
        return t.isEmpty() ? null : t;
    }

    private Integer parseInt(String s) {
        return s == null ? null : Integer.parseInt(s);
    }
}
