package com.edu.sysbiblio.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record PrestamoRequest(
        @NotNull Long usuarioId,
        @NotNull Long libroId,
        LocalDateTime fechaPrestamo,
        LocalDateTime fechaLimite,
        String observaciones) {
}
