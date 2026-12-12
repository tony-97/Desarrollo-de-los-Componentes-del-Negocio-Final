package com.edu.sysbiblio.mapper;

import com.edu.sysbiblio.dto.response.UsuarioResponse;
import com.edu.sysbiblio.model.jpa.Usuario;

public final class UsuarioMapper {

    private UsuarioMapper() {
    }

    public static UsuarioResponse toResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getCodigoUniversitario(),
                usuario.getRol(),
                usuario.isActivo(),
                usuario.getFechaRegistro());
    }
}
