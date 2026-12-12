package com.edu.sysbiblio.mapper;

import com.edu.sysbiblio.dto.response.LibroResponse;
import com.edu.sysbiblio.model.jpa.Libro;

public final class LibroMapper {

    private LibroMapper() {
    }

    public static LibroResponse toResponse(Libro libro) {
        return new LibroResponse(
                libro.getId(),
                libro.getIsbn(),
                libro.getTitulo(),
                libro.getAutor(),
                libro.getEditorial(),
                libro.getAnioPublicacion(),
                libro.getCategoria(),
                libro.getStockTotal(),
                libro.getStockDisponible(),
                libro.isActivo());
    }
}
