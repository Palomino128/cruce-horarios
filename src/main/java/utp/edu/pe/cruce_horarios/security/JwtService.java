package utp.edu.pe.cruce_horarios.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/**
 * Servicio JWT HS256 basado en JJWT 0.12.6.
 * Emite y verifica tokens firmados con el código de usuario (subject) y su rol canónico
 * (ESTUDIANTE, DOCENTE o COORDINADOR).
 */
@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public record JwtClaims(String codigo, String rol, long expiresAtEpochSec) {}

    public JwtService(
            @Value("${app.jwt.secret:UTP-CruceHorarios-2026-JWT-Signing-Key-Change-In-Prod-32B!}") String secret,
            @Value("${app.jwt.expiration-ms:28800000}") long expirationMs) {
        this.signingKey = construirClaveSegura(secret);
        this.expirationMs = Math.max(60_000L, expirationMs);
    }

    public String generarToken(String codigo, String rol) {
        Instant now = Instant.now();
        Instant exp = now.plusMillis(expirationMs);
        String rolNormalizado = normalizarRol(rol);

        return Jwts.builder()
                .subject(codigo)
                .claim("rol", rolNormalizado)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey)
                .compact();
    }

    public Optional<JwtClaims> validarToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();

            String sub = claims.getSubject();
            String rol = claims.get("rol", String.class);
            Date expiration = claims.getExpiration();
            if (sub == null || sub.isBlank() || rol == null || rol.isBlank() || expiration == null) {
                return Optional.empty();
            }
            return Optional.of(new JwtClaims(sub, normalizarRol(rol), expiration.toInstant().getEpochSecond()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public static String normalizarRol(String rol) {
        if (rol == null || rol.isBlank()) {
            return "ESTUDIANTE";
        }
        String norm = rol.trim().toUpperCase();
        if (norm.contains("COORDINADOR")) {
            return "COORDINADOR";
        }
        if (norm.contains("DOCENTE")) {
            return "DOCENTE";
        }
        return "ESTUDIANTE";
    }

    private static SecretKey construirClaveSegura(String secret) {
        byte[] raw = (secret == null ? "" : secret).getBytes(StandardCharsets.UTF_8);
        if (raw.length < 32) {
            try {
                raw = MessageDigest.getInstance("SHA-256").digest(raw);
            } catch (NoSuchAlgorithmException ex) {
                throw new IllegalStateException("Algoritmo SHA-256 no disponible.", ex);
            }
        }
        return Keys.hmacShaKeyFor(raw);
    }
}
