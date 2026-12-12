package com.edu.sysbiblio.dto.response;

import com.edu.sysbiblio.model.jpa.EstadoPrestamo;

import java.time.LocalDateTime;

public record PrestamoResponse(
        Long id,
        Long usuarioId,
        Long libroId,
        LocalDateTime fechaPrestamo,
        LocalDateTime fechaLimite,
        LocalDateTime fechaDevolucion,
        EstadoPrestamo estado,
        String observaciones) {
}
