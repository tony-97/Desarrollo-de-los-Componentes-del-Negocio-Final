package com.edu.sysbiblio.dto.response;

import com.edu.sysbiblio.model.mongo.TipoEvento;

import java.time.LocalDateTime;

public record HistorialPrestamoResponse(
        String id,
        Long prestamoId,
        TipoEvento tipoEvento,
        Long usuarioId,
        String usuarioNombre,
        String usuarioEmail,
        Long libroId,
        String libroTitulo,
        String libroIsbn,
        LocalDateTime fechaEvento,
        String observaciones) {
}
