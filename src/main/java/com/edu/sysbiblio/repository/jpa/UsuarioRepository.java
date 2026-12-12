package com.edu.sysbiblio.repository.jpa;

import com.edu.sysbiblio.model.jpa.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByCodigoUniversitario(String codigoUniversitario);
}
