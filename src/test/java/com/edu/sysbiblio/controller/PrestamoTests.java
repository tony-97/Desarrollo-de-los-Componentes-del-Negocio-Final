package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Libro;
import com.edu.sysbiblio.model.jpa.Prestamo;
import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.model.mongo.TipoEvento;
import com.edu.sysbiblio.repository.jpa.LibroRepository;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.HistorialPrestamoRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PrestamoTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PrestamoRepository prestamoRepository;

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private HistorialPrestamoRepository historialRepository;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void limpiar() {
        tokenRevocadoRepository.deleteAll();
        historialRepository.deleteAll();
        prestamoRepository.deleteAll();
        libroRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void adminCreaPrestamo201DecrementaStockEscribeHistorialYLimite14Dias() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);

        MvcResult creado = mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), libro.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.usuarioId").value(prestatario.getId()))
                .andExpect(jsonPath("$.libroId").value(libro.getId()))
                .andExpect(jsonPath("$.fechaDevolucion").doesNotExist())
                .andReturn();

        LocalDateTime fechaPrestamo = LocalDateTime.parse(
                JsonPath.read(creado.getResponse().getContentAsString(), "$.fechaPrestamo"));
        LocalDateTime fechaLimite = LocalDateTime.parse(
                JsonPath.read(creado.getResponse().getContentAsString(), "$.fechaLimite"));
        assertEquals(14, ChronoUnit.DAYS.between(fechaPrestamo, fechaLimite));

        assertEquals(4, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());

        var historial = historialRepository.findAll();
        assertEquals(1, historial.size());
        assertEquals(TipoEvento.PRESTAMO_CREADO, historial.get(0).getTipoEvento());
        assertEquals(prestatario.getId(), historial.get(0).getUsuarioId());
        assertEquals("Ana Lopez", historial.get(0).getUsuarioNombre());
        assertEquals("ana@uni.edu", historial.get(0).getUsuarioEmail());
        assertEquals(libro.getId(), historial.get(0).getLibroId());
        assertEquals("El Principito", historial.get(0).getLibroTitulo());
        assertEquals("978-001", historial.get(0).getLibroIsbn());
    }

    @Test
    void postConStockCeroDevuelve409() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "Agotado", 1, 0);

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), libro.getId())))
                .andExpect(status().isConflict());
        assertTrue(prestamoRepository.findAll().isEmpty());
    }

    @Test
    void postConTresActivosDevuelve409EnElCuarto() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro l1 = guardarLibro("978-001", "Uno", 1, 1);
        Libro l2 = guardarLibro("978-002", "Dos", 1, 1);
        Libro l3 = guardarLibro("978-003", "Tres", 1, 1);
        Libro l4 = guardarLibro("978-004", "Cuatro", 1, 1);

        crearPrestamo(adminToken, prestatario, l1);
        crearPrestamo(adminToken, prestatario, l2);
        crearPrestamo(adminToken, prestatario, l3);

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), l4.getId())))
                .andExpect(status().isConflict());
        assertEquals(1, libroRepository.findById(l4.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void postDuplicadoActivoMismoLibroDevuelve409() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), libro.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void postLibroOUsuarioInexistenteOInactivoDevuelve404() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Libro inactivo = guardarLibro("978-002", "Inactivo", 1, 1);
        inactivo.setActivo(false);
        libroRepository.save(inactivo);
        Usuario inactivoU = guardarUsuario("beto@uni.edu", Rol.USUARIO);
        inactivoU.setActivo(false);
        usuarioRepository.save(inactivoU);

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(999999L, libro.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), 999999L)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), inactivo.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(inactivoU.getId(), libro.getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void devolver200RestauraStockEscribeHistorialYSegundaVez409() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, prestatario, libro);
        assertEquals(4, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());

        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DEVUELTO"))
                .andExpect(jsonPath("$.fechaDevolucion").exists());

        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
        assertTrue(historialRepository.findAll().stream()
                .anyMatch(h -> h.getTipoEvento() == TipoEvento.DEVOLUCION_REGISTRADA
                        && h.getPrestamoId().equals(prestamo.getId())));

        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void putActualizaFechasYObservacionesSinTocarStock() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fechaPrestamo":"2026-01-01T10:00:00","fechaLimite":"2026-01-20T10:00:00","observaciones":"Renovado"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaLimite").value("2026-01-20T10:00:00"))
                .andExpect(jsonPath("$.observaciones").value("Renovado"))
                .andExpect(jsonPath("$.usuarioId").value(prestatario.getId()))
                .andExpect(jsonPath("$.libroId").value(libro.getId()));

        assertEquals(4, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());

        mockMvc.perform(put("/api/prestamos/999999")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fechaLimite":"2026-01-20T10:00:00"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteActivoRestauraStockYDeleteDevueltoNoRestauraDeNuevo() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo activo = crearPrestamo(adminToken, prestatario, libro);
        assertEquals(4, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());

        mockMvc.perform(delete("/api/prestamos/" + activo.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertTrue(prestamoRepository.findById(activo.getId()).isEmpty());
        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
        assertTrue(historialRepository.findAll().stream()
                .anyMatch(h -> h.getTipoEvento() == TipoEvento.PRESTAMO_ELIMINADO));

        Prestamo devuelto = crearPrestamo(adminToken, prestatario, libro);
        mockMvc.perform(patch("/api/prestamos/" + devuelto.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());

        mockMvc.perform(delete("/api/prestamos/" + devuelto.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void deleteLibroYUsuarioConPrestamoActivoDevuelve409() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(delete("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/usuarios/" + prestatario.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Tras devolver, el guard ya no bloquea
        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/usuarios/" + prestatario.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteLibroConPrestamoVencidoDevuelve409() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        guardarPrestamoDirecto(prestatario, libro, LocalDateTime.now().minusDays(1), EstadoPrestamo.ACTIVO);

        mockMvc.perform(delete("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/usuarios/" + prestatario.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
    }

    @Test
    void vencidosSoloAdminYDevuelveSoloActivosPasadosDeLimite() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        String usuarioToken = login(guardarUsuario("ana@uni.edu", Rol.USUARIO));
        Usuario prestatario = usuarioRepository.findByEmail("ana@uni.edu").orElseThrow();
        Libro l1 = guardarLibro("978-001", "Vencido", 5, 5);
        Libro l2 = guardarLibro("978-002", "Vigente", 5, 5);
        Libro l3 = guardarLibro("978-003", "DevueltoVencido", 5, 5);
        Prestamo vencido = guardarPrestamoDirecto(prestatario, l1, LocalDateTime.now().minusDays(1), EstadoPrestamo.ACTIVO);
        guardarPrestamoDirecto(prestatario, l2, LocalDateTime.now().plusDays(5), EstadoPrestamo.ACTIVO);
        guardarPrestamoDirecto(prestatario, l3, LocalDateTime.now().minusDays(1), EstadoPrestamo.DEVUELTO);

        mockMvc.perform(get("/api/prestamos/vencidos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(vencido.getId()));

        mockMvc.perform(get("/api/prestamos/vencidos")
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void historialPorUsuarioOrdenDescYMisPrestamosSoloPropios() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        String anaToken = login(ana);
        Usuario beto = guardarUsuario("beto@uni.edu", Rol.USUARIO);
        Libro l1 = guardarLibro("978-001", "Uno", 5, 5);
        Libro l2 = guardarLibro("978-002", "Dos", 5, 5);
        Libro l3 = guardarLibro("978-003", "Tres", 5, 5);
        Prestamo viejo = guardarPrestamoDirecto(ana, l1, LocalDateTime.now().minusDays(10),
                LocalDateTime.now().plusDays(4), EstadoPrestamo.ACTIVO);
        Prestamo reciente = guardarPrestamoDirecto(ana, l2, LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(13), EstadoPrestamo.ACTIVO);
        guardarPrestamoDirecto(beto, l3, LocalDateTime.now(),
                LocalDateTime.now().plusDays(14), EstadoPrestamo.ACTIVO);

        mockMvc.perform(get("/api/prestamos/usuario/" + ana.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(reciente.getId()))
                .andExpect(jsonPath("$[1].id").value(viejo.getId()));

        mockMvc.perform(get("/api/prestamos/mis-prestamos")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].usuarioId").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.equalTo(ana.getId().intValue()))));

        mockMvc.perform(get("/api/prestamos/usuario/" + ana.getId())
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void getPorIdAdminCualquieraDuenoSiOtro403Inexistente404() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        String anaToken = login(ana);
        String betoToken = login(guardarUsuario("beto@uni.edu", Rol.USUARIO));
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, ana, libro);

        mockMvc.perform(get("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + betoToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/prestamos/999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void historialEndpointsSoloAdmin() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        String usuarioToken = login(prestatario);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(get("/api/historial")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipoEvento").value("PRESTAMO_CREADO"))
                .andExpect(jsonPath("$[0].prestamoId").value(prestamo.getId()));

        mockMvc.perform(get("/api/historial/prestamo/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/historial")
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/historial/prestamo/" + prestamo.getId())
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioNoAdmin403EnEscriturasYSinToken401() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        String usuarioToken = login(prestatario);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + usuarioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), libro.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + usuarioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"observaciones":"x"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/prestamos"))
                .andExpect(status().isUnauthorized());
        assertFalse(prestamoRepository.findById(prestamo.getId()).orElseThrow().getEstado() == EstadoPrestamo.DEVUELTO);
    }

    @Test
    void listarTodosSoloAdmin() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        String usuarioToken = login(prestatario);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);
        crearPrestamo(adminToken, prestatario, libro);

        mockMvc.perform(get("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/prestamos")
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void getDerivaVencidoSinPersistirlo() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro l1 = guardarLibro("978-001", "Vencido", 5, 5);
        Libro l2 = guardarLibro("978-002", "Vigente", 5, 5);
        Libro l3 = guardarLibro("978-003", "DevueltoVencido", 5, 5);
        Prestamo vencido = guardarPrestamoDirecto(ana, l1, LocalDateTime.now().minusDays(1), EstadoPrestamo.ACTIVO);
        Prestamo vigente = guardarPrestamoDirecto(ana, l2, LocalDateTime.now().plusDays(5), EstadoPrestamo.ACTIVO);
        Prestamo devuelto = guardarPrestamoDirecto(ana, l3, LocalDateTime.now().minusDays(1), EstadoPrestamo.DEVUELTO);

        mockMvc.perform(get("/api/prestamos/" + vencido.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("VENCIDO"));
        mockMvc.perform(get("/api/prestamos/" + vigente.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
        mockMvc.perform(get("/api/prestamos/" + devuelto.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DEVUELTO"));
        // Lo persistido no cambia: sigue ACTIVO en DB
        assertEquals(EstadoPrestamo.ACTIVO,
                prestamoRepository.findById(vencido.getId()).orElseThrow().getEstado());
    }

    @Test
    void putReasignaUsuarioYLibroMueveStockSinHistorialYDevueltoNoMueve() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Usuario beto = guardarUsuario("beto@uni.edu", Rol.USUARIO);
        Libro l1 = guardarLibro("978-001", "Uno", 5, 5);
        Libro l2 = guardarLibro("978-002", "Dos", 2, 2);
        Prestamo prestamo = crearPrestamo(adminToken, ana, l1);
        assertEquals(4, libroRepository.findById(l1.getId()).orElseThrow().getStockDisponible());
        long historialAntes = historialRepository.count();

        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":%d,\"libroId\":%d}".formatted(beto.getId(), l2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(beto.getId()))
                .andExpect(jsonPath("$.libroId").value(l2.getId()));
        assertEquals(5, libroRepository.findById(l1.getId()).orElseThrow().getStockDisponible());
        assertEquals(1, libroRepository.findById(l2.getId()).orElseThrow().getStockDisponible());
        assertEquals(historialAntes, historialRepository.count());

        // DEVUELTO: reasignar no mueve stock
        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        assertEquals(2, libroRepository.findById(l2.getId()).orElseThrow().getStockDisponible());
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":%d,\"libroId\":%d}".formatted(ana.getId(), l1.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(ana.getId()))
                .andExpect(jsonPath("$.libroId").value(l1.getId()));
        assertEquals(5, libroRepository.findById(l1.getId()).orElseThrow().getStockDisponible());
        assertEquals(2, libroRepository.findById(l2.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void putReasignaRespetaInvariantes409Y404() throws Exception {
        String adminToken = login(guardarUsuario("admin@uni.edu", Rol.ADMIN));
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Usuario beto = guardarUsuario("beto@uni.edu", Rol.USUARIO);
        Usuario cata = guardarUsuario("cata@uni.edu", Rol.USUARIO);
        Libro l1 = guardarLibro("978-001", "Uno", 5, 5);
        Libro sinStock = guardarLibro("978-002", "Agotado", 1, 0);
        Libro l3 = guardarLibro("978-003", "Tres", 5, 5);
        Prestamo prestamo = crearPrestamo(adminToken, ana, l1);
        crearPrestamo(adminToken, beto, l1);
        guardarPrestamoDirecto(cata, guardarLibro("978-004", "Cuatro", 1, 1),
                LocalDateTime.now().plusDays(5), EstadoPrestamo.ACTIVO);
        guardarPrestamoDirecto(cata, guardarLibro("978-005", "Cinco", 1, 1),
                LocalDateTime.now().plusDays(5), EstadoPrestamo.ACTIVO);
        guardarPrestamoDirecto(cata, guardarLibro("978-006", "Seis", 1, 1),
                LocalDateTime.now().plusDays(5), EstadoPrestamo.ACTIVO);

        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":999999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libroId\":999999}"))
                .andExpect(status().isNotFound());
        // Libro nuevo sin stock
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libroId\":%d}".formatted(sinStock.getId())))
                .andExpect(status().isConflict());
        // Nuevo usuario ya tiene activo el mismo libro (l1)
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":%d}".formatted(beto.getId())))
                .andExpect(status().isConflict());
        // Nuevo usuario ya tiene 3 activos
        mockMvc.perform(put("/api/prestamos/" + prestamo.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":%d,\"libroId\":%d}".formatted(cata.getId(), l3.getId())))
                .andExpect(status().isConflict());

        // Nada cambió tras los intentos rechazados
        Prestamo intacto = prestamoRepository.findById(prestamo.getId()).orElseThrow();
        assertEquals(ana.getId(), intacto.getUsuario().getId());
        assertEquals(l1.getId(), intacto.getLibro().getId());
        assertEquals(3, libroRepository.findById(l1.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void putDesactivarUsuarioConPrestamoActivoDevuelve409() throws Exception {
        Usuario admin = guardarUsuario("admin@uni.edu", Rol.ADMIN);
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("9780000000081", "Libro Activo", 2, 2);
        String adminToken = login(admin);

        crearPrestamo(adminToken, ana, libro);

        mockMvc.perform(put("/api/usuarios/" + ana.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void porUsuarioDevuelveHistorialDeUsuarioDesactivado() throws Exception {
        Usuario admin = guardarUsuario("admin@uni.edu", Rol.ADMIN);
        Usuario ana = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("9780000000082", "Libro Historial", 2, 2);
        String adminToken = login(admin);

        Prestamo prestamo = crearPrestamo(adminToken, ana, libro);
        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/usuarios/" + ana.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/prestamos/usuario/" + ana.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(prestamo.getId()));
    }

    private Prestamo crearPrestamo(String adminToken, Usuario prestatario, Libro libro) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/prestamos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(prestamoJson(prestatario.getId(), libro.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return prestamoRepository.findById(id.longValue()).orElseThrow();
    }

    private Prestamo guardarPrestamoDirecto(Usuario usuario, Libro libro,
                                            LocalDateTime fechaLimite, EstadoPrestamo estado) {
        return guardarPrestamoDirecto(usuario, libro, LocalDateTime.now().minusDays(20), fechaLimite, estado);
    }

    private Prestamo guardarPrestamoDirecto(Usuario usuario, Libro libro, LocalDateTime fechaPrestamo,
                                            LocalDateTime fechaLimite, EstadoPrestamo estado) {
        Prestamo prestamo = new Prestamo();
        prestamo.setUsuario(usuario);
        prestamo.setLibro(libro);
        prestamo.setFechaPrestamo(fechaPrestamo);
        prestamo.setFechaLimite(fechaLimite);
        prestamo.setEstado(estado);
        return prestamoRepository.save(prestamo);
    }

    private Usuario guardarUsuario(String email, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setNombre(email.startsWith("ana") ? "Ana" : "Test");
        usuario.setApellido(email.startsWith("ana") ? "Lopez" : "User");
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("password123"));
        usuario.setRol(rol);
        usuario.setActivo(true);
        usuario.setFechaRegistro(LocalDateTime.now());
        return usuarioRepository.save(usuario);
    }

    private String login(Usuario usuario) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"password123\"}".formatted(usuario.getEmail())))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private Libro guardarLibro(String isbn, String titulo, int stockTotal, int stockDisponible) {
        Libro libro = new Libro();
        libro.setIsbn(isbn);
        libro.setTitulo(titulo);
        libro.setAutor("Autor Test");
        libro.setEditorial("Editorial Test");
        libro.setAnioPublicacion(2020);
        libro.setCategoria("Ficcion");
        libro.setStockTotal(stockTotal);
        libro.setStockDisponible(stockDisponible);
        libro.setActivo(true);
        return libroRepository.save(libro);
    }

    private String prestamoJson(Long usuarioId, Long libroId) {
        return """
                {"usuarioId":%d,"libroId":%d}
                """.formatted(usuarioId, libroId);
    }
}
