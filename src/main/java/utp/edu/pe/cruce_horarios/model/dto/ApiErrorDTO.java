package utp.edu.pe.cruce_horarios.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorDTO(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> campos
) {
    public ApiErrorDTO(int status, String error, String message, String path) {
        this(Instant.now(), status, error, message, path, null);
    }

    public ApiErrorDTO(int status, String error, String message, String path, Map<String, String> campos) {
        this(Instant.now(), status, error, message, path, campos);
    }
}
