package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.request.ActualizarUsuarioRequest;
import com.edu.sysbiblio.dto.request.CrearUsuarioRequest;
import com.edu.sysbiblio.dto.response.UsuarioResponse;
import com.edu.sysbiblio.exception.ConflictException;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.edu.sysbiblio.mapper.UsuarioMapper;
import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PrestamoRepository prestamoRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PrestamoRepository prestamoRepository,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.prestamoRepository = prestamoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UsuarioResponse> listarTodos() {
        return usuarioRepository.findAll().stream().map(UsuarioMapper::toResponse).toList();
    }

    public UsuarioResponse obtener(Long id) {
        return UsuarioMapper.toResponse(buscar(id));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public UsuarioResponse crear(CrearUsuarioRequest request) {
        return crearInterno(request.nombre(), request.apellido(), request.email(), request.password(),
                request.codigoUniversitario(), request.rol());
    }

    // Única ruta de creación: register (rol forzado USUARIO vía AuthService) y crear ADMIN pasan por aquí
    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public UsuarioResponse crearInterno(String nombre, String apellido, String email, String password,
                                        String codigoUniversitario, Rol rol) {
        String emailLimpio = email.trim();
        String codigo = limpiarCodigo(codigoUniversitario);

        if (usuarioRepository.existsByEmail(emailLimpio)) {
            throw new ConflictException("Ya existe un usuario con ese email");
        }
        if (codigo != null && usuarioRepository.existsByCodigoUniversitario(codigo)) {
            throw new ConflictException("Ya existe un usuario con ese código universitario");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setEmail(emailLimpio);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setCodigoUniversitario(codigo);
        usuario.setRol(rol);
        usuario.setActivo(true);
        usuario.setFechaRegistro(LocalDateTime.now());
        return UsuarioMapper.toResponse(usuarioRepository.save(usuario));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public UsuarioResponse actualizar(Long id, ActualizarUsuarioRequest request) {
        Usuario usuario = buscar(id);

        String email = request.email() == null ? null : request.email().trim();
        if (email != null && usuarioRepository.existsByEmailAndIdNot(email, id)) {
            throw new ConflictException("Ya existe un usuario con ese email");
        }
        String codigo = request.codigoUniversitario() == null ? null
                : limpiarCodigo(request.codigoUniversitario());
        boolean codigoCambia = request.codigoUniversitario() != null
                && !java.util.Objects.equals(codigo, usuario.getCodigoUniversitario());
        if (codigoCambia && codigo != null && usuarioRepository.existsByCodigoUniversitarioAndIdNot(codigo, id)) {
            throw new ConflictException("Ya existe un usuario con ese código universitario");
        }

        if (request.nombre() != null) {
            usuario.setNombre(request.nombre());
        }
        if (request.apellido() != null) {
            usuario.setApellido(request.apellido());
        }
        if (email != null) {
            usuario.setEmail(email);
        }
        if (request.password() != null && !request.password().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.password()));
        }
        if (codigoCambia) {
            usuario.setCodigoUniversitario(codigo);
        }
        if (request.rol() != null) {
            usuario.setRol(request.rol());
        }
        if (request.activo() != null) {
            if (!request.activo() && usuario.isActivo()
                    && prestamoRepository.existsByUsuarioIdAndEstado(id, EstadoPrestamo.ACTIVO)) {
                throw new ConflictException("No se puede desactivar un usuario con préstamos activos");
            }
            usuario.setActivo(request.activo());
        }
        return UsuarioMapper.toResponse(usuarioRepository.save(usuario));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public void eliminar(Long id) {
        if (prestamoRepository.existsByUsuarioIdAndEstado(id, EstadoPrestamo.ACTIVO)) {
            throw new ConflictException("No se puede eliminar un usuario con préstamos activos");
        }
        Usuario usuario = buscar(id);
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    public List<UsuarioResponse> porRol(Rol rol) {
        return usuarioRepository.findActivosByRol(rol).stream().map(UsuarioMapper::toResponse).toList();
    }

    public List<UsuarioResponse> buscar(String q) {
        if (q == null || q.isBlank()) {
            return listarTodos();
        }
        return usuarioRepository.buscarPorNombreApellidoOEmail(q.trim()).stream()
                .map(UsuarioMapper::toResponse).toList();
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    private String limpiarCodigo(String codigo) {
        return codigo == null || codigo.isBlank() ? null : codigo.trim();
    }
}
