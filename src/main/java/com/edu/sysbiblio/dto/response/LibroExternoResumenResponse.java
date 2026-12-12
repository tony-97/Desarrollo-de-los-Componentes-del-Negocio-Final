package com.edu.sysbiblio.dto.response;

import java.util.List;

public record LibroExternoResumenResponse(
        String id,
        String titulo,
        List<String> autores,
        String editorial,
        String fechaPublicacion,
        String descripcion) {
}
