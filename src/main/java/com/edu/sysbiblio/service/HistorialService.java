package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.response.HistorialPrestamoResponse;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.edu.sysbiblio.mapper.HistorialPrestamoMapper;
import com.edu.sysbiblio.repository.mongo.HistorialPrestamoRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class HistorialService {

    private final HistorialPrestamoRepository historialRepository;

    public HistorialService(HistorialPrestamoRepository historialRepository) {
        this.historialRepository = historialRepository;
    }

    public List<HistorialPrestamoResponse> listar() {
        return historialRepository.findAll().stream().map(HistorialPrestamoMapper::toResponse).toList();
    }

    public HistorialPrestamoResponse obtener(String id) {
        return HistorialPrestamoMapper.toResponse(historialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Historial no encontrado")));
    }

    public List<HistorialPrestamoResponse> porPrestamo(Long prestamoId) {
        return historialRepository.findByPrestamoIdOrderByFechaEventoDesc(prestamoId).stream()
                .map(HistorialPrestamoMapper::toResponse).toList();
    }
}
