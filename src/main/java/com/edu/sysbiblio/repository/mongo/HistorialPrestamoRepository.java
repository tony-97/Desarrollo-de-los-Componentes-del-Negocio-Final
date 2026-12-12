package com.edu.sysbiblio.repository.mongo;

import com.edu.sysbiblio.model.mongo.HistorialPrestamo;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface HistorialPrestamoRepository extends MongoRepository<HistorialPrestamo, String> {

    List<HistorialPrestamo> findByPrestamoIdOrderByFechaEventoDesc(Long prestamoId);
}
