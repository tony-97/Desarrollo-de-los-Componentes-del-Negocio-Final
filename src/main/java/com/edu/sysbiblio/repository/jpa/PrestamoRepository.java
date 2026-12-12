package com.edu.sysbiblio.repository.jpa;

import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Prestamo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface PrestamoRepository extends JpaRepository<Prestamo, Long> {

    long countByUsuarioIdAndEstado(Long usuarioId, EstadoPrestamo estado);

    long countByLibroIdAndEstado(Long libroId, EstadoPrestamo estado);

    boolean existsByUsuarioIdAndLibroIdAndEstado(Long usuarioId, Long libroId, EstadoPrestamo estado);

    boolean existsByLibroIdAndEstadoIn(Long libroId, Collection<EstadoPrestamo> estados);

    boolean existsByUsuarioIdAndEstadoIn(Long usuarioId, Collection<EstadoPrestamo> estados);

    // VENCIDO nunca se persiste: vencido = ACTIVO con fechaLimite pasada
    @Query("SELECT p FROM Prestamo p WHERE p.estado = 'ACTIVO' AND p.fechaLimite < :fecha")
    List<Prestamo> findVencidos(@Param("fecha") LocalDateTime fecha);

    @Query("SELECT p FROM Prestamo p WHERE p.usuario.id = :usuarioId ORDER BY p.fechaPrestamo DESC")
    List<Prestamo> findByUsuarioIdOrderByFechaPrestamoDesc(@Param("usuarioId") Long usuarioId);
}
