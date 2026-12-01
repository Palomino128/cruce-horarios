package utp.edu.pe.cruce_horarios;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import utp.edu.pe.cruce_horarios.exception.ConflictoHorarioException;
import utp.edu.pe.cruce_horarios.exception.GlobalExceptionHandler;
import utp.edu.pe.cruce_horarios.exception.RecursoNoEncontradoException;
import utp.edu.pe.cruce_horarios.exception.ReglaNegocioException;
import utp.edu.pe.cruce_horarios.model.dto.ApiErrorDTO;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private HttpServletRequest mockReq(String uri) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn(uri);
        return req;
    }

    @Test
    void debeFormatearErroresEstandarizados400_401_403_404_409() {
        ResponseEntity<ApiErrorDTO> r400 = handler.handleBadRequest(
                new ReglaNegocioException("Duración inválida"), mockReq("/api/horarios/reprogramaciones"));
        assertEquals(HttpStatus.BAD_REQUEST, r400.getStatusCode());
        assertEquals(400, r400.getBody().status());
        assertEquals("/api/horarios/reprogramaciones", r400.getBody().path());
        assertNotNull(r400.getBody().timestamp());

        ResponseEntity<ApiErrorDTO> r401 = handler.handleUnauthorized(
                new BadCredentialsException("Credenciales inválidas"), mockReq("/api/auth/login"));
        assertEquals(HttpStatus.UNAUTHORIZED, r401.getStatusCode());
        assertEquals(401, r401.getBody().status());

        ResponseEntity<ApiErrorDTO> r403 = handler.handleForbidden(
                new AccessDeniedException("Denegado"), mockReq("/api/horarios/reprogramaciones/1/confirmar"));
        assertEquals(HttpStatus.FORBIDDEN, r403.getStatusCode());
        assertEquals(403, r403.getBody().status());

        ResponseEntity<ApiErrorDTO> r404 = handler.handleNotFound(
                new RecursoNoEncontradoException("No existe"), mockReq("/api/horarios/reprogramaciones/99"));
        assertEquals(HttpStatus.NOT_FOUND, r404.getStatusCode());
        assertEquals(404, r404.getBody().status());

        ResponseEntity<ApiErrorDTO> r409 = handler.handleConflict(
                new ConflictoHorarioException("Cruce de aula A101"), mockReq("/api/horarios/reprogramaciones"));
        assertEquals(HttpStatus.CONFLICT, r409.getStatusCode());
        assertEquals(409, r409.getBody().status());
        assertEquals("Cruce de aula A101", r409.getBody().message());
    }
}
