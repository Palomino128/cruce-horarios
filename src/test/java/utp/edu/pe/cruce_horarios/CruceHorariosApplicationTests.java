package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import utp.edu.pe.cruce_horarios.config.DataSeeder;
import utp.edu.pe.cruce_horarios.controller.AuthController;
import utp.edu.pe.cruce_horarios.exception.RecursoNoEncontradoException;
import utp.edu.pe.cruce_horarios.model.entity.Coordinador;
import utp.edu.pe.cruce_horarios.model.entity.Docente;
import utp.edu.pe.cruce_horarios.model.entity.Estudiante;
import utp.edu.pe.cruce_horarios.repository.CoordinadorRepository;
import utp.edu.pe.cruce_horarios.repository.DocenteRepository;
import utp.edu.pe.cruce_horarios.repository.EstudianteRepository;
import utp.edu.pe.cruce_horarios.repository.HorarioPresencialRepository;
import utp.edu.pe.cruce_horarios.repository.MatriculaRepository;
import utp.edu.pe.cruce_horarios.security.JwtService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CruceHorariosApplicationTests {

    private static final String TEST_SECRET = "UTP-CruceHorarios-Test-JWT-Key-With-At-Least-32-Bytes!";

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private CoordinadorRepository coordinadorRepository;

    @Mock
    private DocenteRepository docenteRepository;

    @Mock
    private EstudianteRepository estudianteRepository;

    @Mock
    private HorarioPresencialRepository horarioPresencialRepository;

    @Mock
    private MatriculaRepository matriculaRepository;

    @Test
    void authControllerAutenticaConBcryptYEmiteJwtConRolDetectado() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService(TEST_SECRET, 3_600_000L);
        AuthController authController = new AuthController(
                docenteRepository, estudianteRepository, coordinadorRepository, jwtService, encoder);

        String hash = encoder.encode("MiClaveSegura#2026");

        Coordinador coord = new Coordinador("COORD-01", "Antony Acosta", "coord@utp.edu.pe", "INGENIERÍA DE SISTEMAS");
        coord.setPasswordHash(hash);
        when(coordinadorRepository.findByCodigoIgnoreCase("COORD-01")).thenReturn(Optional.of(coord));

        ResponseEntity<?> resCoord = authController.login(new AuthController.LoginRequest("coord-01", "MiClaveSegura#2026"));
        assertEquals(HttpStatus.OK, resCoord.getStatusCode());
        AuthController.LoginResponse bodyCoord = assertInstanceOf(AuthController.LoginResponse.class, resCoord.getBody());
        assertEquals("Coordinador Académico", bodyCoord.rol());
        JwtService.JwtClaims claimsCoord = jwtService.validarToken(bodyCoord.token()).orElseThrow();
        assertEquals("COORD-01", claimsCoord.codigo());
        assertEquals("COORDINADOR", claimsCoord.rol());

        // Contraseña incorrecta -> BadCredentialsException (401 vía GlobalExceptionHandler)
        assertThrows(BadCredentialsException.class,
                () -> authController.login(new AuthController.LoginRequest("coord-01", "otraClave")));

        // Docente
        Docente doc = new Docente("DOC-101", "Ricardo", "Paredes");
        doc.setPasswordHash(hash);
        when(coordinadorRepository.findByCodigoIgnoreCase("DOC-101")).thenReturn(Optional.empty());
        when(docenteRepository.findByCodigo("DOC-101")).thenReturn(Optional.of(doc));

        ResponseEntity<?> resDoc = authController.login(new AuthController.LoginRequest("DOC-101", "MiClaveSegura#2026"));
        assertEquals(HttpStatus.OK, resDoc.getStatusCode());
        AuthController.LoginResponse bodyDoc = assertInstanceOf(AuthController.LoginResponse.class, resDoc.getBody());
        assertEquals("Docente", bodyDoc.rol());
        assertEquals("DOCENTE", jwtService.validarToken(bodyDoc.token()).orElseThrow().rol());

        // Estudiante
        Estudiante est = new Estudiante("U23231304", "Sayely", "Alarcón");
        est.setPasswordHash(hash);
        when(coordinadorRepository.findByCodigoIgnoreCase("U23231304")).thenReturn(Optional.empty());
        when(docenteRepository.findByCodigo("U23231304")).thenReturn(Optional.empty());
        when(estudianteRepository.findByCodigo("U23231304")).thenReturn(Optional.of(est));

        ResponseEntity<?> resEst = authController.login(new AuthController.LoginRequest("U23231304", "MiClaveSegura#2026"));
        assertEquals(HttpStatus.OK, resEst.getStatusCode());
        AuthController.LoginResponse bodyEst = assertInstanceOf(AuthController.LoginResponse.class, resEst.getBody());
        assertEquals("Estudiante", bodyEst.rol());
        assertEquals("ESTUDIANTE", jwtService.validarToken(bodyEst.token()).orElseThrow().rol());

        // Usuario inexistente -> RecursoNoEncontradoException (404 vía GlobalExceptionHandler)
        when(coordinadorRepository.findByCodigoIgnoreCase("NO-EXISTE")).thenReturn(Optional.empty());
        when(docenteRepository.findByCodigo("NO-EXISTE")).thenReturn(Optional.empty());
        when(estudianteRepository.findByCodigo("NO-EXISTE")).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class,
                () -> authController.login(new AuthController.LoginRequest("NO-EXISTE", "MiClaveSegura#2026")));
    }

    @Test
    void jwtServiceGeneraValidaYRechazaTokensAlterados() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3_600_000L);
        String token = jwtService.generarToken("DOC-101", "DOCENTE");
        assertNotNull(token);
        assertEquals(3, token.split("\\.").length);

        Optional<JwtService.JwtClaims> claims = jwtService.validarToken(token);
        assertTrue(claims.isPresent());
        assertEquals("DOC-101", claims.get().codigo());
        assertEquals("DOCENTE", claims.get().rol());

        // Token manipulado debe ser rechazado
        assertTrue(jwtService.validarToken(token + "tampered").isEmpty());
        assertTrue(jwtService.validarToken("").isEmpty());
    }

    @Test
    void dataSeederEsIdempotenteYNuncaEjecutaDeleteAlArrancar() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        when(coordinadorRepository.count()).thenReturn(31L);
        when(docenteRepository.count()).thenReturn(807L);
        when(estudianteRepository.count()).thenReturn(35997L);
        when(horarioPresencialRepository.count()).thenReturn(10227L);
        when(matriculaRepository.count()).thenReturn(163195L);

        DataSeeder seeder = new DataSeeder(
                jdbcTemplate,
                coordinadorRepository,
                docenteRepository,
                estudianteRepository,
                horarioPresencialRepository,
                matriculaRepository,
                encoder,
                "ClaveInicial#2026"
        );

        seeder.run();

        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
        verify(jdbcTemplate).update(contains("UPDATE coordinadores SET password_hash"), anyString());
        verify(jdbcTemplate).update(contains("UPDATE docentes SET password_hash"), anyString());
        verify(jdbcTemplate).update(contains("UPDATE estudiantes SET password_hash"), anyString());
    }
}
