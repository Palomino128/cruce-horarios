package utp.edu.pe.cruce_horarios.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import utp.edu.pe.cruce_horarios.model.enums.TipoSalonClase;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;

/**
 * Carga inicial idempotente de una sola vez contra Neon PostgreSQL.
 * Nunca ejecuta DELETE FROM: únicamente inserta cuando la tabla respectiva está vacía (count() == 0)
 * e inicializa password_hash con BCrypt desde ${DEFAULT_USER_PASSWORD} solo si es nulo.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final int BATCH_SIZE = 2000;

    private final JdbcTemplate jdbcTemplate;
    private final CoordinadorRepository coordinadorRepository;
    private final DocenteRepository docenteRepository;
    private final EstudianteRepository estudianteRepository;
    private final HorarioPresencialRepository horarioPresencialRepository;
    private final MatriculaRepository matriculaRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultUserPassword;

    public DataSeeder(JdbcTemplate jdbcTemplate,
                      CoordinadorRepository coordinadorRepository,
                      DocenteRepository docenteRepository,
                      EstudianteRepository estudianteRepository,
                      HorarioPresencialRepository horarioPresencialRepository,
                      MatriculaRepository matriculaRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${app.security.default-user-password:${DEFAULT_USER_PASSWORD:}}") String defaultUserPassword) {
        this.jdbcTemplate = jdbcTemplate;
        this.coordinadorRepository = coordinadorRepository;
        this.docenteRepository = docenteRepository;
        this.estudianteRepository = estudianteRepository;
        this.horarioPresencialRepository = horarioPresencialRepository;
        this.matriculaRepository = matriculaRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultUserPassword = defaultUserPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (coordinadorRepository.count() == 0) {
            ClassPathResource csvCoord = new ClassPathResource("data/coordinadores.csv");
            if (csvCoord.exists()) {
                List<String[]> rows = leerFilasCsv("data/coordinadores.csv");
                batchInsert(
                        "INSERT INTO coordinadores (codigo, nombre_completo, correo, carrera) VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING",
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3]}
                );
                log.info("Sembrados {} coordinadores (1 por carrera).", rows.size());
            }
        }

        if (docenteRepository.count() == 0) {
            ClassPathResource csvDoc = new ClassPathResource("data/docentes.csv");
            if (csvDoc.exists()) {
                List<String[]> rows = leerFilasCsv("data/docentes.csv");
                batchInsert(
                        "INSERT INTO docentes (codigo, nombres, apellidos, nombre_completo, tipo_contrato) VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING",
                        rows,
                        cols -> new Object[]{
                                cols[0],
                                cols[1],
                                cols[2],
                                cols.length > 3 && !cols[3].isBlank() ? cols[3] : (cols[1] + " " + cols[2]).trim(),
                                cols.length > 4 && !cols[4].isBlank() ? cols[4].trim() : "TIEMPO_PARCIAL"
                        }
                );
                log.info("Sembrados {} docentes con nombres únicos.", rows.size());
            }
        }

        if (estudianteRepository.count() == 0) {
            ClassPathResource csvEst = new ClassPathResource("data/estudiantes_presenciales.csv");
            if (csvEst.exists()) {
                List<String[]> rows = leerFilasCsv("data/estudiantes_presenciales.csv");
                batchInsert(
                        "INSERT INTO estudiantes (codigo, nombres, apellidos, nombre_completo, carrera) VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING",
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3], cols.length > 4 ? cols[4] : null}
                );
                log.info("Sembrados {} estudiantes 100% únicos en la universidad.", rows.size());
            }
        }

        if (horarioPresencialRepository.count() == 0) {
            ClassPathResource csvPresencial = new ClassPathResource("data/horarios_presenciales.csv");
            if (csvPresencial.exists()) {
                List<String[]> rows = leerFilasCsv("data/horarios_presenciales.csv");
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
                            boolean esVirtual = claseUp.startsWith("AV");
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
                log.info("Base presencial sembrada (carga única): {} registros.", rows.size());
            }
        }

        // Asegurar tipo_contrato de forma idempotente solo cuando esté nulo (deduplicado por curso|seccion|dia|hora_inicio|hora_fin)
        jdbcTemplate.execute("""
                UPDATE docentes d
                SET tipo_contrato = CASE
                    WHEN COALESCE((
                        SELECT SUM(s.horas_prog)
                        FROM (
                            SELECT DISTINCT UPPER(COALESCE(hp.curso, '')) AS curso,
                                            UPPER(COALESCE(hp.seccion, '')) AS seccion,
                                            UPPER(COALESCE(hp.dia_clase, '')) AS dia,
                                            hp.hora_inicio,
                                            hp.hora_fin,
                                            COALESCE(hp.horas_prog, 2) AS horas_prog
                            FROM horarios_presenciales hp
                            WHERE UPPER(hp.cod_docente) = UPPER(d.codigo)
                        ) s
                    ), 0) >= 33 THEN 'TIEMPO_COMPLETO'
                    ELSE 'TIEMPO_PARCIAL'
                END
                WHERE d.tipo_contrato IS NULL
                """);

        // Inicializar password_hash con BCrypt desde ${DEFAULT_USER_PASSWORD} solo cuando sea nulo
        if (defaultUserPassword != null && !defaultUserPassword.isBlank()) {
            String defaultHash = defaultUserPassword.startsWith("$2")
                    ? defaultUserPassword
                    : passwordEncoder.encode(defaultUserPassword);
            int cUpd = jdbcTemplate.update("UPDATE coordinadores SET password_hash = ? WHERE password_hash IS NULL", defaultHash);
            int dUpd = jdbcTemplate.update("UPDATE docentes SET password_hash = ? WHERE password_hash IS NULL", defaultHash);
            int eUpd = jdbcTemplate.update("UPDATE estudiantes SET password_hash = ? WHERE password_hash IS NULL", defaultHash);
            if (cUpd + dUpd + eUpd > 0) {
                log.info("Inicializados hashes BCrypt faltantes (coordinadores={}, docentes={}, estudiantes={}).", cUpd, dUpd, eUpd);
            }
        } else {
            log.warn("DEFAULT_USER_PASSWORD no configurada: se omite la inicialización automática de password_hash.");
        }

        if (matriculaRepository.count() == 0) {
            ClassPathResource csvMat = new ClassPathResource("data/matriculas_presenciales.csv");
            if (csvMat.exists()) {
                List<String[]> rows = leerFilasCsv("data/matriculas_presenciales.csv");
                batchInsert(
                        """
                        INSERT INTO matriculas
                        (estudiante_codigo, estudiante_nombre_completo, cod_curso, curso, seccion, carrera)
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (estudiante_codigo, cod_curso) DO NOTHING
                        """,
                        rows,
                        cols -> new Object[]{cols[0], cols[1], cols[2], cols[3], cols[4], cols[5]}
                );
                log.info("Matrículas sembradas en lote (carga única): {} registros presenciales.", rows.size());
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
