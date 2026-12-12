package com.edu.sysbiblio.dto.request;

import com.edu.sysbiblio.model.jpa.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

// shortcut: null field means "keep current value" on PUT, upgrade to JsonNullable/PATCH if explicit null-clearing is needed
public record ActualizarUsuarioRequest(
        @Size(min = 1) String nombre,
        @Size(min = 1) String apellido,
        @Email String email,
        String password,
        String codigoUniversitario,
        Rol rol,
        Boolean activo) {
}
