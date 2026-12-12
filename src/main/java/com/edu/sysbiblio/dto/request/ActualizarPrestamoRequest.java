package com.edu.sysbiblio.dto.request;

import java.time.LocalDateTime;

// PUT puede reasignar usuario/libro (null = no cambia); el stock se mueve en el servicio si el préstamo no está DEVUELTO
public record ActualizarPrestamoRequest(
        Long usuarioId,
        Long libroId,
        LocalDateTime fechaPrestamo,
        LocalDateTime fechaLimite,
        String observaciones) {
}
