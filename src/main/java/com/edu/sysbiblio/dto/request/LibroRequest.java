package com.edu.sysbiblio.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record LibroRequest(
        @NotBlank String isbn,
        @NotBlank String titulo,
        @NotBlank String autor,
        String editorial,
        Integer anioPublicacion,
        @NotBlank String categoria,
        @NotNull @PositiveOrZero Integer stockTotal,
        @NotNull @PositiveOrZero Integer stockDisponible) {
}
