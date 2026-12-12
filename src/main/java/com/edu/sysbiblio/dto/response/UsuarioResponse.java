package com.edu.sysbiblio.dto.response;

import com.edu.sysbiblio.model.jpa.Rol;

import java.time.LocalDateTime;

public record UsuarioResponse(
        Long id,
        String nombre,
        String apellido,
        String email,
        String codigoUniversitario,
        Rol rol,
        boolean activo,
        LocalDateTime fechaRegistro) {
}
