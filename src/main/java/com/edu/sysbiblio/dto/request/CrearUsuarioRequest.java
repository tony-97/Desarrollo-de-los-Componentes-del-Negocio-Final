package com.edu.sysbiblio.dto.request;

import com.edu.sysbiblio.model.jpa.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CrearUsuarioRequest(
        @NotBlank String nombre,
        @NotBlank String apellido,
        @NotBlank @Email String email,
        @NotBlank String password,
        String codigoUniversitario,
        @NotNull Rol rol) {
}
