package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.dto.response.LibroExternoResponse;
import com.edu.sysbiblio.dto.response.LibroExternoResumenResponse;
import com.edu.sysbiblio.service.LibroExternoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/libros/externos")
@Tag(name = "Libros externos", description = "Búsqueda de metadatos en catálogos externos (Open Library y Google Books)")
public class LibroExternoController {

    private final LibroExternoService libroExternoService;

    public LibroExternoController(LibroExternoService libroExternoService) {
        this.libroExternoService = libroExternoService;
    }

    @Operation(summary = "Buscar un libro externo por ISBN en Open Library (síncrono, RestTemplate)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Metadatos del libro externo encontrados"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "404", description = "ISBN desconocido en Open Library"),
            @ApiResponse(responseCode = "502", description = "Open Library respondió error o no fue posible contactarlo"),
            @ApiResponse(responseCode = "504", description = "Tiempo de espera agotado consultando Open Library")
    })
    @GetMapping("/isbn/{isbn}")
    public ResponseEntity<LibroExternoResponse> buscarPorIsbn(@PathVariable String isbn) {
        return ResponseEntity.ok(libroExternoService.buscarPorIsbn(isbn));
    }

    @Operation(summary = "Buscar libros externos por título o autor en Google Books (asíncrono, WebClient)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de libros externos coincidentes"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o revocado"),
            @ApiResponse(responseCode = "502", description = "Google Books respondió error o no fue posible contactarlo"),
            @ApiResponse(responseCode = "504", description = "Tiempo de espera agotado consultando Google Books")
    })
    @GetMapping("/buscar")
    public ResponseEntity<List<LibroExternoResumenResponse>> buscar(@RequestParam String q) {
        return ResponseEntity.ok(libroExternoService.buscar(q));
    }
}
