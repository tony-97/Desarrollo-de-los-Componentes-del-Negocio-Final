package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.dto.request.ActualizarPrestamoRequest;
import com.edu.sysbiblio.dto.request.PrestamoRequest;
import com.edu.sysbiblio.dto.response.PrestamoResponse;
import com.edu.sysbiblio.service.PrestamoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/prestamos")
@Tag(name = "Préstamos", description = "Circulación: préstamos, devoluciones y vencidos")
public class PrestamoController {

    private final PrestamoService prestamoService;

    public PrestamoController(PrestamoService prestamoService) {
        this.prestamoService = prestamoService;
    }

    @Operation(summary = "Listar todos los préstamos (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de préstamos"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN")
    })
    @GetMapping
    public ResponseEntity<List<PrestamoResponse>> listar() {
        return ResponseEntity.ok(prestamoService.listar());
    }

    @Operation(summary = "Listar préstamos vencidos: ACTIVO con fechaLimite pasada (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamos vencidos"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN")
    })
    @GetMapping("/vencidos")
    public ResponseEntity<List<PrestamoResponse>> vencidos() {
        return ResponseEntity.ok(prestamoService.vencidos());
    }

    @Operation(summary = "Historial de préstamos de un usuario, más reciente primero (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamos del usuario"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    })
    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<PrestamoResponse>> porUsuario(@PathVariable Long usuarioId) {
        return ResponseEntity.ok(prestamoService.porUsuario(usuarioId));
    }

    @Operation(summary = "Mis préstamos (usuario autenticado)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamos propios"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado")
    })
    @GetMapping("/mis-prestamos")
    public ResponseEntity<List<PrestamoResponse>> misPrestamos(Authentication authentication) {
        return ResponseEntity.ok(prestamoService.misPrestamos(authentication));
    }

    @Operation(summary = "Obtener un préstamo: ADMIN cualquiera, USUARIO solo el propio")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamo encontrado"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Préstamo de otro usuario"),
            @ApiResponse(responseCode = "404", description = "Préstamo no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<PrestamoResponse> obtener(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(prestamoService.obtener(id, authentication));
    }

    @Operation(summary = "Crear un préstamo (solo ADMIN): descuenta stock y audita en Mongo")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Préstamo creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o fechas inconsistentes"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Usuario o libro no encontrado o inactivo"),
            @ApiResponse(responseCode = "409", description = "Sin stock, 3 activos alcanzados o duplicado activo del mismo libro")
    })
    @PostMapping
    public ResponseEntity<PrestamoResponse> crear(@Valid @RequestBody PrestamoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(prestamoService.crear(request));
    }

    @Operation(summary = "Registrar devolución (solo ADMIN): restaura stock y audita en Mongo")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamo devuelto"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Préstamo no encontrado"),
            @ApiResponse(responseCode = "409", description = "El préstamo ya fue devuelto")
    })
    @PatchMapping("/{id}/devolver")
    public ResponseEntity<PrestamoResponse> devolver(@PathVariable Long id) {
        return ResponseEntity.ok(prestamoService.devolver(id));
    }

    @Operation(summary = "Actualizar fechas/observaciones de un préstamo (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Préstamo actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o fechas inconsistentes"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Préstamo no encontrado"),
            @ApiResponse(responseCode = "409", description = "Conflicto de stock, tope de préstamos o duplicado activo")
    })
    @PutMapping("/{id}")
    public ResponseEntity<PrestamoResponse> actualizar(@PathVariable Long id,
                                                         @Valid @RequestBody ActualizarPrestamoRequest request) {
        return ResponseEntity.ok(prestamoService.actualizar(id, request));
    }

    @Operation(summary = "Eliminar un préstamo (solo ADMIN): si no fue devuelto restaura stock y audita en Mongo")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Préstamo eliminado"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Requiere rol ADMIN"),
            @ApiResponse(responseCode = "404", description = "Préstamo no encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        prestamoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
