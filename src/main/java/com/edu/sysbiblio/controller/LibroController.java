package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.dto.request.LibroRequest;
import com.edu.sysbiblio.dto.response.LibroResponse;
import com.edu.sysbiblio.service.LibroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/libros")
@Tag(name = "Libros", description = "Catálogo de libros de la biblioteca")
public class LibroController {

    private final LibroService libroService;

    public LibroController(LibroService libroService) {
        this.libroService = libroService;
    }

    @Operation(summary = "Listar libros activos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de libros activos"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado")
    })
    @GetMapping
    public ResponseEntity<List<LibroResponse>> listar() {
        return ResponseEntity.ok(libroService.listarActivos());
    }

    @Operation(summary = "Buscar libros activos por título o autor")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Libros coincidentes"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado")
    })
    @GetMapping("/buscar")
    public ResponseEntity<List<LibroResponse>> buscar(@RequestParam String q) {
        return ResponseEntity.ok(libroService.buscar(q));
    }

    @Operation(summary = "Listar libros disponibles (stock mayor que cero) por categoría")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Libros disponibles en la categoría"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado")
    })
    @GetMapping("/disponibles")
    public ResponseEntity<List<LibroResponse>> disponibles(@RequestParam String categoria) {
        return ResponseEntity.ok(libroService.disponiblesPorCategoria(categoria));
    }

    @Operation(summary = "Obtener un libro activo por ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Libro encontrado"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "404", description = "Libro no encontrado o inactivo")
    })
    @GetMapping("/{id}")
    public ResponseEntity<LibroResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(libroService.obtenerPorId(id));
    }

    @Operation(summary = "Crear un libro (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Libro creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o stock inconsistente"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN puede crear libros"),
            @ApiResponse(responseCode = "409", description = "ISBN duplicado")
    })
    @PostMapping
    public ResponseEntity<LibroResponse> crear(@Valid @RequestBody LibroRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(libroService.crear(request));
    }

    @Operation(summary = "Actualizar un libro (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Libro actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o stock inconsistente"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN puede actualizar libros"),
            @ApiResponse(responseCode = "404", description = "Libro no encontrado o inactivo"),
            @ApiResponse(responseCode = "409", description = "ISBN duplicado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<LibroResponse> actualizar(@PathVariable Long id,
                                                     @Valid @RequestBody LibroRequest request) {
        return ResponseEntity.ok(libroService.actualizar(id, request));
    }

    @Operation(summary = "Eliminar lógicamente un libro (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Libro eliminado lógicamente"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN puede eliminar libros"),
            @ApiResponse(responseCode = "404", description = "Libro no encontrado o inactivo"),
            @ApiResponse(responseCode = "409", description = "El libro tiene préstamos activos")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        libroService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
