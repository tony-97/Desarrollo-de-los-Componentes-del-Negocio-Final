package com.edu.sysbiblio.repository.jpa;

import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByCodigoUniversitario(String codigoUniversitario);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByCodigoUniversitarioAndIdNot(String codigoUniversitario, Long id);

    List<Usuario> findByActivoTrue();

    @Query("SELECT u FROM Usuario u WHERE u.activo = true AND u.rol = :rol")
    List<Usuario> findActivosByRol(@Param("rol") Rol rol);

    @Query("SELECT u FROM Usuario u WHERE u.activo = true AND ("
            + "LOWER(u.nombre) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(u.apellido) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')))")
    List<Usuario> buscarPorNombreApellidoOEmail(@Param("q") String q);
}
