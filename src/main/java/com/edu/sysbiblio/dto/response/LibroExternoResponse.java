package com.edu.sysbiblio.dto.response;

import java.util.List;

public record LibroExternoResponse(
        String isbn,
        String titulo,
        String fechaPublicacion,
        Integer numeroPaginas,
        List<String> publishers) {
}
