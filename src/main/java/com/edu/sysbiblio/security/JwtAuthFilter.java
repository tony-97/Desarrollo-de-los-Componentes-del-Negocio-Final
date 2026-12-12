package com.edu.sysbiblio.security;

import com.edu.sysbiblio.exception.GlobalExceptionHandler;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final TokenRevocadoRepository tokenRevocadoRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, UsuarioRepository usuarioRepository,
                         TokenRevocadoRepository tokenRevocadoRepository, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
        this.tokenRevocadoRepository = tokenRevocadoRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // En rutas públicas (misma lista permitAll de SecurityConfig) un Bearer inválido se ignora y se sigue sin autenticar
        if (esPublica(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);
        Claims claims;
        try {
            claims = jwtService.parseClaims(token);
        } catch (JwtException | IllegalArgumentException ex) {
            escribir401(response, request, "Token inválido o expirado");
            return;
        }

        if (tokenRevocadoRepository.existsByToken(token)) {
            escribir401(response, request, "Token revocado");
            return;
        }

        Usuario usuario = usuarioRepository.findByEmail(claims.getSubject()).orElse(null);
        if (usuario == null || !usuario.isActivo()) {
            escribir401(response, request, "Usuario inactivo o inexistente");
            return;
        }

        var authority = new SimpleGrantedAuthority("ROLE_" + usuario.getRol().name());
        var authentication = new UsernamePasswordAuthenticationToken(
                usuario.getEmail(), null, List.of(authority));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    static boolean esPublica(String path) {
        for (String pattern : SecurityConfig.PUBLIC_PATHS) {
            if (PATH_MATCHER.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    static void escribirJson(HttpServletResponse response, HttpServletRequest request, ObjectMapper mapper,
                             HttpStatus status, String message) throws IOException {
        var body = GlobalExceptionHandler.ErrorResponse.of(status, message, request.getRequestURI(), Map.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), body);
    }

    private void escribir401(HttpServletResponse response, HttpServletRequest request, String message) throws IOException {
        escribirJson(response, request, objectMapper, HttpStatus.UNAUTHORIZED, message);
    }
}
