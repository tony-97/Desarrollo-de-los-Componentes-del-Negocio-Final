package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.dto.response.HistorialPrestamoResponse;
import com.edu.sysbiblio.service.HistorialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/historial")
@Tag(name = "Historial de préstamos", description = "Auditoría en MongoDB de préstamos (solo ADMIN)")
public class HistorialController {

    private final HistorialService historialService;

    public HistorialController(HistorialService historialService) {
        this.historialService = historialService;
    }

    @Operation(summary = "Listar todo el historial de préstamos (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Entradas de historial"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN")
    })
    @GetMapping
    public ResponseEntity<List<HistorialPrestamoResponse>> listar() {
        return ResponseEntity.ok(historialService.listar());
    }

    @Operation(summary = "Historial de un préstamo, más reciente primero (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Entradas del préstamo"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN")
    })
    @GetMapping("/prestamo/{prestamoId}")
    public ResponseEntity<List<HistorialPrestamoResponse>> porPrestamo(@PathVariable Long prestamoId) {
        return ResponseEntity.ok(historialService.porPrestamo(prestamoId));
    }

    @Operation(summary = "Obtener una entrada de historial por ID (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Entrada encontrada"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Historial no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<HistorialPrestamoResponse> obtener(@PathVariable String id) {
        return ResponseEntity.ok(historialService.obtener(id));
    }
}
