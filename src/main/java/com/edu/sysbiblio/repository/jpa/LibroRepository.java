package com.edu.sysbiblio.repository.jpa;

import com.edu.sysbiblio.model.jpa.Libro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LibroRepository extends JpaRepository<Libro, Long> {

    List<Libro> findByActivoTrue();

    Optional<Libro> findByIdAndActivoTrue(Long id);

    boolean existsByIsbn(String isbn);

    boolean existsByIsbnAndIdNot(String isbn, Long id);

    @Query("SELECT l FROM Libro l WHERE l.activo = true AND (LOWER(l.titulo) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.autor) LIKE LOWER(CONCAT('%', :q, '%')))")
    List<Libro> buscarPorTituloOAutor(@Param("q") String q);

    @Query("SELECT l FROM Libro l WHERE l.activo = true AND l.stockDisponible > 0 "
            + "AND LOWER(l.categoria) = LOWER(:categoria)")
    List<Libro> findDisponiblesPorCategoria(@Param("categoria") String categoria);
}
