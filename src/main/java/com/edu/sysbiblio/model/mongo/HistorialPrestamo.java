package com.edu.sysbiblio.model.mongo;

import com.edu.sysbiblio.model.jpa.Prestamo;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "historial_prestamos")
@Getter
@Setter
@NoArgsConstructor
public class HistorialPrestamo {

    @Id
    private String id;

    private Long prestamoId;

    private TipoEvento tipoEvento;

    // snapshot plano (strings) al momento del evento
    private Long usuarioId;
    private String usuarioNombre;
    private String usuarioEmail;

    private Long libroId;
    private String libroTitulo;
    private String libroIsbn;

    private LocalDateTime fechaEvento;

    private String observaciones;

    public static HistorialPrestamo desde(Prestamo prestamo, TipoEvento tipoEvento) {
        HistorialPrestamo historial = new HistorialPrestamo();
        historial.setPrestamoId(prestamo.getId());
        historial.setTipoEvento(tipoEvento);
        historial.setUsuarioId(prestamo.getUsuario().getId());
        historial.setUsuarioNombre(prestamo.getUsuario().getNombre() + " " + prestamo.getUsuario().getApellido());
        historial.setUsuarioEmail(prestamo.getUsuario().getEmail());
        historial.setLibroId(prestamo.getLibro().getId());
        historial.setLibroTitulo(prestamo.getLibro().getTitulo());
        historial.setLibroIsbn(prestamo.getLibro().getIsbn());
        historial.setFechaEvento(LocalDateTime.now());
        historial.setObservaciones(prestamo.getObservaciones());
        return historial;
    }
}
