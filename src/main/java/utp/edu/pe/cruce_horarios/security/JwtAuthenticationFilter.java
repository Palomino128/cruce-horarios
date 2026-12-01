package utp.edu.pe.cruce_horarios.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            Optional<JwtService.JwtClaims> claimsOpt = jwtService.validarToken(token);
            if (claimsOpt.isPresent() && SecurityContextHolder.getContext().getAuthentication() == null) {
                JwtService.JwtClaims claims = claimsOpt.get();
                String authority = mapearRolAAuthority(claims.rol());
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        claims.codigo(),
                        null,
                        List.of(new SimpleGrantedAuthority(authority))
                );
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        filterChain.doFilter(request, response);
    }

    public static String mapearRolAAuthority(String rol) {
        if (rol == null) {
            return "ROLE_ESTUDIANTE";
        }
        String norm = rol.trim().toUpperCase();
        if (norm.contains("COORDINADOR")) {
            return "ROLE_COORDINADOR";
        }
        if (norm.contains("DOCENTE")) {
            return "ROLE_DOCENTE";
        }
        return "ROLE_ESTUDIANTE";
    }
}
