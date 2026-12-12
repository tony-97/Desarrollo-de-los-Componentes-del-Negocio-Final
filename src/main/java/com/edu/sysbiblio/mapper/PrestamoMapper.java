package com.edu.sysbiblio.mapper;

import com.edu.sysbiblio.dto.response.PrestamoResponse;
import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Prestamo;

import java.time.LocalDateTime;

public final class PrestamoMapper {

    private PrestamoMapper() {
    }

    public static PrestamoResponse toResponse(Prestamo prestamo) {
        // VENCIDO se deriva al leer (persistido sigue ACTIVO): ACTIVO pasado de fechaLimite
        EstadoPrestamo estado = prestamo.getEstado();
        if (estado == EstadoPrestamo.ACTIVO && prestamo.getFechaLimite() != null
                && prestamo.getFechaLimite().isBefore(LocalDateTime.now())) {
            estado = EstadoPrestamo.VENCIDO;
        }
        return new PrestamoResponse(
                prestamo.getId(),
                prestamo.getUsuario().getId(),
                prestamo.getLibro().getId(),
                prestamo.getFechaPrestamo(),
                prestamo.getFechaLimite(),
                prestamo.getFechaDevolucion(),
                estado,
                prestamo.getObservaciones());
    }
}
