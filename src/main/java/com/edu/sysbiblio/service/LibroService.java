package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.request.LibroRequest;
import com.edu.sysbiblio.dto.response.LibroResponse;
import com.edu.sysbiblio.exception.ConflictException;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.edu.sysbiblio.mapper.LibroMapper;
import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Libro;
import com.edu.sysbiblio.repository.jpa.LibroRepository;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LibroService {

    private final LibroRepository libroRepository;
    private final PrestamoRepository prestamoRepository;

    public LibroService(LibroRepository libroRepository, PrestamoRepository prestamoRepository) {
        this.libroRepository = libroRepository;
        this.prestamoRepository = prestamoRepository;
    }

    public List<LibroResponse> listarActivos() {
        return libroRepository.findByActivoTrue().stream().map(LibroMapper::toResponse).toList();
    }

    public LibroResponse obtenerPorId(Long id) {
        return LibroMapper.toResponse(buscarActivo(id));
    }

    public List<LibroResponse> buscar(String q) {
        return libroRepository.buscarPorTituloOAutor(q).stream().map(LibroMapper::toResponse).toList();
    }

    public List<LibroResponse> disponiblesPorCategoria(String categoria) {
        return libroRepository.findDisponiblesPorCategoria(categoria).stream().map(LibroMapper::toResponse).toList();
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public LibroResponse crear(LibroRequest request) {
        validarStock(request);
        String isbn = request.isbn().trim();
        if (libroRepository.existsByIsbn(isbn)) {
            throw new ConflictException("Ya existe un libro con ese ISBN");
        }
        Libro libro = new Libro();
        aplicar(request, isbn, libro);
        libro.setActivo(true);
        return LibroMapper.toResponse(libroRepository.save(libro));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public LibroResponse actualizar(Long id, LibroRequest request) {
        validarStock(request);
        Libro libro = buscarActivo(id);
        // Invariante de stock: lo prestado (ACTIVO, incluye vencidos derivados) no se puede "desprestar" por PUT
        long activos = prestamoRepository.countByLibroIdAndEstado(id, EstadoPrestamo.ACTIVO);
        if (request.stockTotal() < activos
                || request.stockDisponible() > request.stockTotal() - activos) {
            throw new ConflictException("El stock indicado no respeta las copias prestadas");
        }
        String isbn = request.isbn().trim();
        if (libroRepository.existsByIsbnAndIdNot(isbn, id)) {
            throw new ConflictException("Ya existe un libro con ese ISBN");
        }
        aplicar(request, isbn, libro);
        return LibroMapper.toResponse(libroRepository.save(libro));
    }

    @Transactional(transactionManager = "mysqlTransactionManager", rollbackFor = Exception.class)
    public void eliminar(Long id) {
        if (prestamoRepository.existsByLibroIdAndEstadoIn(id,
                List.of(EstadoPrestamo.ACTIVO, EstadoPrestamo.VENCIDO))) {
            throw new ConflictException("No se puede eliminar un libro con préstamos activos");
        }
        Libro libro = buscarActivo(id);
        libro.setActivo(false);
        libroRepository.save(libro);
    }

    private Libro buscarActivo(Long id) {
        return libroRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Libro no encontrado"));
    }

    private void validarStock(LibroRequest request) {
        if (request.stockDisponible() > request.stockTotal()) {
            throw new IllegalArgumentException("stockDisponible no puede ser mayor que stockTotal");
        }
    }

    private void aplicar(LibroRequest request, String isbn, Libro libro) {
        libro.setIsbn(isbn);
        libro.setTitulo(request.titulo());
        libro.setAutor(request.autor());
        libro.setEditorial(request.editorial());
        libro.setAnioPublicacion(request.anioPublicacion());
        libro.setCategoria(request.categoria());
        libro.setStockTotal(request.stockTotal());
        libro.setStockDisponible(request.stockDisponible());
    }
}
