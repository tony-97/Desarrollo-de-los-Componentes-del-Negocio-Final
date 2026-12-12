package com.edu.sysbiblio.dto.request;

import java.time.LocalDateTime;

// shortcut: PUT no cambia usuario/libro/estado a propósito; cambiarlos ahí rompería el stock sin devolver/crear. Se crea/borra un préstamo en su lugar.
public record ActualizarPrestamoRequest(
        LocalDateTime fechaPrestamo,
        LocalDateTime fechaLimite,
        String observaciones) {
}
