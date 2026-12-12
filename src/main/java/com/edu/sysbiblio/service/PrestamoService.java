package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.request.ActualizarPrestamoRequest;
import com.edu.sysbiblio.dto.request.PrestamoRequest;
import com.edu.sysbiblio.dto.response.PrestamoResponse;
import com.edu.sysbiblio.exception.ConflictException;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.edu.sysbiblio.mapper.PrestamoMapper;
import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Libro;
import com.edu.sysbiblio.model.jpa.Prestamo;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.model.mongo.HistorialPrestamo;
import com.edu.sysbiblio.model.mongo.TipoEvento;
import com.edu.sysbiblio.repository.jpa.LibroRepository;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.HistorialPrestamoRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PrestamoService {

    private final PrestamoRepository prestamoRepository;
    private final LibroRepository libroRepository;
    private final UsuarioRepository usuarioRepository;
    private final HistorialPrestamoRepository historialRepository;

    public PrestamoService(PrestamoRepository prestamoRepository, LibroRepository libroRepository,
                           UsuarioRepository usuarioRepository,
                           HistorialPrestamoRepository historialRepository) {
        this.prestamoRepository = prestamoRepository;
        this.libroRepository = libroRepository;
        this.usuarioRepository = usuarioRepository;
        this.historialRepository = historialRepository;
    }

    public List<PrestamoResponse> listar() {
        return prestamoRepository.findAll().stream().map(PrestamoMapper::toResponse).toList();
    }

    public PrestamoResponse obtener(Long id, Authentication authentication) {
        Prestamo prestamo = buscar(id);
        if (!esAdmin(authentication) && !esDelUsuario(prestamo, authentication)) {
            throw new AccessDeniedException("No puede ver préstamos de otro usuario");
        }
        return PrestamoMapper.toResponse(prestamo);
    }

    private boolean esDelUsuario(Prestamo prestamo, Authentication authentication) {
        return prestamo.getUsuario().getEmail().equals(authentication.getName());
    }

    public List<PrestamoResponse> vencidos() {
        // VENCIDO es derivado por query (ACTIVO + fechaLimite pasada), nunca se persiste
        return prestamoRepository.findVencidos(LocalDateTime.now()).stream()
                .map(PrestamoMapper::toResponse).toList();
    }

    public List<PrestamoResponse> porUsuario(Long usuarioId) {
        buscarUsuario(usuarioId);
        return prestamoRepository.findByUsuarioIdOrderByFechaPrestamoDesc(usuarioId).stream()
                .map(PrestamoMapper::toResponse).toList();
    }

    public List<PrestamoResponse> misPrestamos(Authentication authentication) {
        Usuario usuario = usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return prestamoRepository.findByUsuarioIdOrderByFechaPrestamoDesc(usuario.getId()).stream()
                .map(PrestamoMapper::toResponse).toList();
    }

    // Mongo al final y sin catch: si falla, la tx MySQL hace rollback (prestamo + stock)
    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public PrestamoResponse crear(PrestamoRequest request) {
        Usuario usuario = buscarUsuario(request.usuarioId());
        Libro libro = libroRepository.findByIdAndActivoTrue(request.libroId())
                .orElseThrow(() -> new ResourceNotFoundException("Libro no encontrado"));

        if (libro.getStockDisponible() <= 0) {
            throw new ConflictException("El libro no tiene stock disponible");
        }
        if (prestamoRepository.countByUsuarioIdAndEstado(usuario.getId(), EstadoPrestamo.ACTIVO) >= 3) {
            throw new ConflictException("El usuario ya tiene 3 préstamos activos");
        }
        if (prestamoRepository.existsByUsuarioIdAndLibroIdAndEstado(
                usuario.getId(), libro.getId(), EstadoPrestamo.ACTIVO)) {
            throw new ConflictException("El usuario ya tiene un préstamo activo de este libro");
        }

        LocalDateTime fechaPrestamo = request.fechaPrestamo() != null
                ? request.fechaPrestamo() : LocalDateTime.now();
        LocalDateTime fechaLimite = request.fechaLimite() != null
                ? request.fechaLimite() : fechaPrestamo.plusDays(14);
        if (fechaLimite.isBefore(fechaPrestamo)) {
            throw new IllegalArgumentException("fechaLimite no puede ser anterior a fechaPrestamo");
        }

        libro.setStockDisponible(libro.getStockDisponible() - 1);
        libroRepository.saveAndFlush(libro);

        Prestamo prestamo = new Prestamo();
        prestamo.setUsuario(usuario);
        prestamo.setLibro(libro);
        prestamo.setFechaPrestamo(fechaPrestamo);
        prestamo.setFechaLimite(fechaLimite);
        prestamo.setEstado(EstadoPrestamo.ACTIVO);
        prestamo.setObservaciones(request.observaciones());
        Prestamo guardado = prestamoRepository.saveAndFlush(prestamo);

        historialRepository.save(snapshot(guardado, TipoEvento.PRESTAMO_CREADO));
        return PrestamoMapper.toResponse(guardado);
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public PrestamoResponse devolver(Long id) {
        Prestamo prestamo = buscar(id);
        if (prestamo.getEstado() == EstadoPrestamo.DEVUELTO) {
            throw new ConflictException("El préstamo ya fue devuelto");
        }
        prestamo.setFechaDevolucion(LocalDateTime.now());
        prestamo.setEstado(EstadoPrestamo.DEVUELTO);
        Prestamo guardado = prestamoRepository.saveAndFlush(prestamo);

        Libro libro = prestamo.getLibro();
        libro.setStockDisponible(libro.getStockDisponible() + 1);
        libroRepository.saveAndFlush(libro);

        historialRepository.save(snapshot(guardado, TipoEvento.DEVOLUCION_REGISTRADA));
        return PrestamoMapper.toResponse(guardado);
    }

    // PUT toca fechas/observaciones y puede reasignar usuario/libro (null = no cambia), moviendo stock solo si no está DEVUELTO; sin entrada de historial
    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public PrestamoResponse actualizar(Long id, ActualizarPrestamoRequest request) {
        Prestamo prestamo = buscar(id);
        LocalDateTime fechaPrestamo = request.fechaPrestamo() != null
                ? request.fechaPrestamo() : prestamo.getFechaPrestamo();
        LocalDateTime fechaLimite = request.fechaLimite() != null
                ? request.fechaLimite() : prestamo.getFechaLimite();
        if (fechaLimite.isBefore(fechaPrestamo)) {
            throw new IllegalArgumentException("fechaLimite no puede ser anterior a fechaPrestamo");
        }

        boolean devuelto = prestamo.getEstado() == EstadoPrestamo.DEVUELTO;
        boolean cambiaLibro = request.libroId() != null && !request.libroId().equals(prestamo.getLibro().getId());
        boolean cambiaUsuario = request.usuarioId() != null && !request.usuarioId().equals(prestamo.getUsuario().getId());
        Libro nuevoLibro = prestamo.getLibro();
        Usuario nuevoUsuario = prestamo.getUsuario();

        if (cambiaLibro) {
            nuevoLibro = libroRepository.findById(request.libroId())
                    .orElseThrow(() -> new ResourceNotFoundException("Libro no encontrado"));
            if (!devuelto && !nuevoLibro.isActivo()) {
                throw new ConflictException("El libro destino no está activo");
            }
        }
        if (cambiaUsuario) {
            nuevoUsuario = buscarUsuario(request.usuarioId());
        }

        if (!devuelto && (cambiaLibro || cambiaUsuario)) {
            if (cambiaUsuario
                    && prestamoRepository.countByUsuarioIdAndEstado(nuevoUsuario.getId(), EstadoPrestamo.ACTIVO) >= 3) {
                throw new ConflictException("El usuario ya tiene 3 préstamos activos");
            }
            if (prestamoRepository.existsByUsuarioIdAndLibroIdAndEstado(
                    nuevoUsuario.getId(), nuevoLibro.getId(), EstadoPrestamo.ACTIVO)) {
                throw new ConflictException("El usuario ya tiene un préstamo activo de este libro");
            }
            if (cambiaLibro) {
                if (nuevoLibro.getStockDisponible() <= 0) {
                    throw new ConflictException("El libro destino no tiene stock disponible");
                }
                Libro viejoLibro = prestamo.getLibro();
                viejoLibro.setStockDisponible(Math.min(viejoLibro.getStockTotal(), viejoLibro.getStockDisponible() + 1));
                libroRepository.saveAndFlush(viejoLibro);
                nuevoLibro.setStockDisponible(nuevoLibro.getStockDisponible() - 1);
                libroRepository.saveAndFlush(nuevoLibro);
            }
            prestamo.setUsuario(nuevoUsuario);
            prestamo.setLibro(nuevoLibro);
        } else if (devuelto) {
            prestamo.setUsuario(nuevoUsuario);
            prestamo.setLibro(nuevoLibro);
        }

        prestamo.setFechaPrestamo(fechaPrestamo);
        prestamo.setFechaLimite(fechaLimite);
        if (request.observaciones() != null) {
            prestamo.setObservaciones(request.observaciones());
        }
        return PrestamoMapper.toResponse(prestamoRepository.saveAndFlush(prestamo));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public void eliminar(Long id) {
        Prestamo prestamo = buscar(id);
        HistorialPrestamo historial = snapshot(prestamo, TipoEvento.PRESTAMO_ELIMINADO);
        boolean noDevuelto = prestamo.getEstado() != EstadoPrestamo.DEVUELTO;
        Libro libro = prestamo.getLibro();

        prestamoRepository.delete(prestamo);
        prestamoRepository.flush();

        if (noDevuelto) {
            libro.setStockDisponible(libro.getStockDisponible() + 1);
            libroRepository.saveAndFlush(libro);
        }
        historialRepository.save(historial);
    }

    private Prestamo buscar(Long id) {
        return prestamoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));
    }

    private Usuario buscarUsuario(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        if (!usuario.isActivo()) {
            throw new ResourceNotFoundException("Usuario no encontrado");
        }
        return usuario;
    }

    private boolean esAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private HistorialPrestamo snapshot(Prestamo prestamo, TipoEvento tipoEvento) {
        HistorialPrestamo historial = new HistorialPrestamo();
        historial.setPrestamoId(prestamo.getId());
        historial.setTipoEvento(tipoEvento);
        historial.setUsuarioId(prestamo.getUsuario().getId());
        historial.setUsuarioNombre(prestamo.getUsuario().getNombre() + " " + prestamo.getUsuario().getApellido());
        historial.setUsuarioEmail(prestamo.getUsuario().getEmail());
        historial.setLibroId(prestamo.getLibro().getId());
        historial.setLibroTitulo(prestamo.getLibro().getTitulo());
        historial.setLibroIsbn(prestamo.getLibro().getIsbn());
        historial.setFechaEvento(LocalDateTime.now());
        historial.setObservaciones(prestamo.getObservaciones());
        return historial;
    }
}
