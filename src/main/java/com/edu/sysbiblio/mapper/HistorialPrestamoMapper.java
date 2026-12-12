package com.edu.sysbiblio.mapper;

import com.edu.sysbiblio.dto.response.HistorialPrestamoResponse;
import com.edu.sysbiblio.model.mongo.HistorialPrestamo;

public final class HistorialPrestamoMapper {

    private HistorialPrestamoMapper() {
    }

    public static HistorialPrestamoResponse toResponse(HistorialPrestamo historial) {
        return new HistorialPrestamoResponse(
                historial.getId(),
                historial.getPrestamoId(),
                historial.getTipoEvento(),
                historial.getUsuarioId(),
                historial.getUsuarioNombre(),
                historial.getUsuarioEmail(),
                historial.getLibroId(),
                historial.getLibroTitulo(),
                historial.getLibroIsbn(),
                historial.getFechaEvento(),
                historial.getObservaciones());
    }
}
