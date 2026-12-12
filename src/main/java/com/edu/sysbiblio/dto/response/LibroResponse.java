package com.edu.sysbiblio.dto.response;

public record LibroResponse(
        Long id,
        String isbn,
        String titulo,
        String autor,
        String editorial,
        Integer anioPublicacion,
        String categoria,
        Integer stockTotal,
        Integer stockDisponible,
        boolean activo) {
}
