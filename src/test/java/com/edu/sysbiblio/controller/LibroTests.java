package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.EstadoPrestamo;
import com.edu.sysbiblio.model.jpa.Libro;
import com.edu.sysbiblio.model.jpa.Prestamo;
import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.LibroRepository;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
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
class LibroTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PrestamoRepository prestamoRepository;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void limpiar() {
        tokenRevocadoRepository.deleteAll();
        prestamoRepository.deleteAll();
        libroRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void adminCreaLibro201YUsuarioLoObtienePorId() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        String usuarioToken = crearYLoguear("ana@uni.edu", Rol.USUARIO);

        MvcResult creado = mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "El Principito", "Antoine", 5, 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("978-001"))
                .andExpect(jsonPath("$.titulo").value("El Principito"))
                .andExpect(jsonPath("$.autor").value("Antoine"))
                .andExpect(jsonPath("$.categoria").value("Ficcion"))
                .andExpect(jsonPath("$.stockTotal").value(5))
                .andExpect(jsonPath("$.stockDisponible").value(5))
                .andExpect(jsonPath("$.activo").value(true))
                .andReturn();
        Number id = JsonPath.read(creado.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(get("/api/libros/" + id).header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("El Principito"));
    }

    @Test
    void listaSoloActivosYGetPorIdInexistenteOInactivoEs404() throws Exception {
        String usuarioToken = crearYLoguear("ana@uni.edu", Rol.USUARIO);
        Libro activo = guardarLibro("978-001", "Activo Uno", "Autor Uno", "Ficcion", 3, 3, true);
        guardarLibro("978-002", "Activo Dos", "Autor Dos", "Historia", 2, 2, true);
        Libro inactivo = guardarLibro("978-003", "Inactivo", "Autor Tres", "Ficcion", 1, 1, false);

        mockMvc.perform(get("/api/libros").header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].titulo").value(org.hamcrest.Matchers.hasItem("Activo Uno")))
                .andExpect(jsonPath("$[*].titulo").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("Inactivo"))));

        mockMvc.perform(get("/api/libros/" + activo.getId()).header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Activo Uno"));

        mockMvc.perform(get("/api/libros/" + inactivo.getId()).header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/libros/999999").header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void buscarPorTituloOAutorExcluyeInactivos() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        guardarLibro("978-001", "Cien años de soledad", "Gabriel Garcia", "Ficcion", 4, 4, true);
        guardarLibro("978-002", "El laberinto", "Gabriel Garcia", "Ficcion", 1, 0, true);
        guardarLibro("978-003", "Soledad inactiva", "Otro Autor", "Historia", 1, 1, false);

        mockMvc.perform(get("/api/libros/buscar")
                        .param("q", "soledad")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Cien años de soledad"));

        mockMvc.perform(get("/api/libros/buscar")
                        .param("q", "Garcia")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void disponiblesPorCategoriaSoloConStockMayorQueCero() throws Exception {
        String usuarioToken = crearYLoguear("ana@uni.edu", Rol.USUARIO);
        guardarLibro("978-001", "Disponible", "Autor Uno", "Ficcion", 3, 2, true);
        guardarLibro("978-002", "Agotado", "Autor Dos", "Ficcion", 3, 0, true);
        guardarLibro("978-003", "Otra Categoria", "Autor Tres", "Historia", 3, 3, true);
        guardarLibro("978-004", "Inactivo Disponible", "Autor Cuatro", "Ficcion", 3, 3, false);

        mockMvc.perform(get("/api/libros/disponibles")
                        .param("categoria", "ficcion")
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Disponible"))
                .andExpect(jsonPath("$[0].stockDisponible").value(2));
    }

    @Test
    void postIsbnDuplicadoDevuelve409() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "El Principito", "Antoine", 5, 5)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Otro Titulo", "Otro Autor", 1, 1)))
                .andExpect(status().isConflict());
    }

    @Test
    void postConStockInvalidoDevuelve400() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "El Principito", "Antoine", 2, 5)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-002", "El Principito", "Antoine", -1, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.stockTotal").exists());

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-003", "", "Antoine", 1, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.titulo").exists());
    }

    @Test
    void putActualiza200YValidaDuplicadoEInexistente() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        Libro libro = guardarLibro("978-001", "Titulo Viejo", "Autor Viejo", "Ficcion", 5, 5, true);
        guardarLibro("978-002", "Titulo Otro", "Autor Otro", "Historia", 1, 1, true);

        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Titulo Nuevo", "Autor Nuevo", 7, 6)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Titulo Nuevo"))
                .andExpect(jsonPath("$.stockTotal").value(7))
                .andExpect(jsonPath("$.stockDisponible").value(6));

        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-002", "Titulo Nuevo", "Autor Nuevo", 7, 6)))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/libros/999999")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-999", "Titulo Nuevo", "Autor Nuevo", 7, 6)))
                .andExpect(status().isNotFound());
    }

    @Test
    void putStockNoPuedeChocarConPrestamosActivos409YDevolverNoDesborda() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        crearYLoguear("ana@uni.edu", Rol.USUARIO);
        Usuario prestatario = usuarioRepository.findByEmail("ana@uni.edu").orElseThrow();
        // 1 copia prestada: total 5, disponible 4
        Libro libro = guardarLibro("978-001", "Prestado", "Autor", "Ficcion", 5, 4, true);
        Prestamo prestamo = new Prestamo();
        prestamo.setUsuario(prestatario);
        prestamo.setLibro(libro);
        prestamo.setFechaPrestamo(LocalDateTime.now().minusDays(1));
        prestamo.setFechaLimite(LocalDateTime.now().plusDays(13));
        prestamo.setEstado(EstadoPrestamo.ACTIVO);
        prestamo = prestamoRepository.save(prestamo);

        // disponible = total ignoraría la copia prestada -> 409
        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Prestado", "Autor", 5, 5)))
                .andExpect(status().isConflict());
        // total < activos -> 409
        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Prestado", "Autor", 0, 0)))
                .andExpect(status().isConflict());
        // PUT válido respeta la copia prestada -> 200
        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Prestado", "Autor", 5, 4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockDisponible").value(4));

        // Devolver tras el PUT legítimo nunca supera stockTotal
        mockMvc.perform(patch("/api/prestamos/" + prestamo.getId() + "/devolver")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(5,
                libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void deleteEsSoftDelete204YLuegoGetEs404() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        Libro libro = guardarLibro("978-001", "Titulo Viejo", "Autor Viejo", "Ficcion", 5, 5, true);

        mockMvc.perform(delete("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/libros")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        org.junit.jupiter.api.Assertions.assertFalse(
                libroRepository.findById(libro.getId()).orElseThrow().isActivo());

        mockMvc.perform(delete("/api/libros/999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void usuarioNoAdminRecibe403EnPostPutYDelete() throws Exception {
        String adminToken = crearYLoguear("admin@uni.edu", Rol.ADMIN);
        String usuarioToken = crearYLoguear("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "Titulo", "Autor", "Ficcion", 5, 5, true);

        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + usuarioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-002", "Nuevo", "Autor", 1, 1)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + usuarioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-001", "Editado", "Autor", 1, 1)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/libros/" + libro.getId())
                        .header("Authorization", "Bearer " + usuarioToken))
                .andExpect(status().isForbidden());

        // ADMIN sigue teniendo acceso de escritura
        mockMvc.perform(post("/api/libros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(libroJson("978-002", "Nuevo", "Autor", 1, 1)))
                .andExpect(status().isCreated());
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/libros"))
                .andExpect(status().isUnauthorized());
    }

    private String crearYLoguear(String email, Rol rol) throws Exception {
        Usuario usuario = new Usuario();
        usuario.setNombre("Test");
        usuario.setApellido("User");
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("password123"));
        usuario.setRol(rol);
        usuario.setActivo(true);
        usuario.setFechaRegistro(LocalDateTime.now());
        usuarioRepository.save(usuario);

        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"password123\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private Libro guardarLibro(String isbn, String titulo, String autor, String categoria,
                               int stockTotal, int stockDisponible, boolean activo) {
        Libro libro = new Libro();
        libro.setIsbn(isbn);
        libro.setTitulo(titulo);
        libro.setAutor(autor);
        libro.setEditorial("Editorial Test");
        libro.setAnioPublicacion(2020);
        libro.setCategoria(categoria);
        libro.setStockTotal(stockTotal);
        libro.setStockDisponible(stockDisponible);
        libro.setActivo(activo);
        return libroRepository.save(libro);
    }

    private String libroJson(String isbn, String titulo, String autor, int stockTotal, int stockDisponible) {
        return """
                {"isbn":"%s","titulo":"%s","autor":"%s","editorial":"Editorial Test","anioPublicacion":2020,"categoria":"Ficcion","stockTotal":%d,"stockDisponible":%d}
                """.formatted(isbn, titulo, autor, stockTotal, stockDisponible);
    }
}
