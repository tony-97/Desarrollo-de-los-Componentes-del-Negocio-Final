package com.edu.sysbiblio.mapper;

import com.edu.sysbiblio.dto.response.PrestamoResponse;
import com.edu.sysbiblio.model.jpa.Prestamo;

public final class PrestamoMapper {

    private PrestamoMapper() {
    }

    public static PrestamoResponse toResponse(Prestamo prestamo) {
        return new PrestamoResponse(
                prestamo.getId(),
                prestamo.getUsuario().getId(),
                prestamo.getLibro().getId(),
                prestamo.getFechaPrestamo(),
                prestamo.getFechaLimite(),
                prestamo.getFechaDevolucion(),
                prestamo.getEstado(),
                prestamo.getObservaciones());
    }
}
