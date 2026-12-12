package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.request.LoginRequest;
import com.edu.sysbiblio.dto.request.RegisterRequest;
import com.edu.sysbiblio.dto.response.LoginResponse;
import com.edu.sysbiblio.dto.response.UsuarioResponse;
import com.edu.sysbiblio.exception.ConflictException;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.edu.sysbiblio.mapper.UsuarioMapper;
import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.model.mongo.TokenRevocado;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import com.edu.sysbiblio.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final TokenRevocadoRepository tokenRevocadoRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarioRepository, TokenRevocadoRepository tokenRevocadoRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRevocadoRepository = tokenRevocadoRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public UsuarioResponse register(RegisterRequest request) {
        String email = request.email().trim();
        String codigo = request.codigoUniversitario() == null || request.codigoUniversitario().isBlank()
                ? null : request.codigoUniversitario().trim();

        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe un usuario con ese email");
        }
        if (codigo != null && usuarioRepository.existsByCodigoUniversitario(codigo)) {
            throw new ConflictException("Ya existe un usuario con ese código universitario");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(request.nombre());
        usuario.setApellido(request.apellido());
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(request.password()));
        usuario.setCodigoUniversitario(codigo);
        usuario.setRol(Rol.USUARIO);
        usuario.setActivo(true);
        usuario.setFechaRegistro(LocalDateTime.now());
        return UsuarioMapper.toResponse(usuarioRepository.save(usuario));
    }

    public LoginResponse login(LoginRequest request) {
        Usuario usuario = usuarioRepository.findByEmail(request.email().trim())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        if (!usuario.isActivo() || !passwordEncoder.matches(request.password(), usuario.getPassword())) {
            throw new BadCredentialsException("Credenciales inválidas");
        }
        return new LoginResponse(jwtService.generateToken(usuario.getEmail()));
    }

    public UsuarioResponse perfil(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return UsuarioMapper.toResponse(usuario);
    }

    public void logout(String token) {
        var claims = jwtService.parseClaims(token);
        LocalDateTime expiracion = LocalDateTime.ofInstant(claims.getExpiration().toInstant(), ZoneOffset.UTC);
        tokenRevocadoRepository.save(new TokenRevocado(token, expiracion));
    }
}
