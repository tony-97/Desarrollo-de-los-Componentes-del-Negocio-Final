package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.Libro;
import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.model.mongo.HistorialPrestamo;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PrestamoRollbackTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PrestamoRepository prestamoRepository;

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @MockitoSpyBean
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
    void siMongoFallaRollbackPrestamoYStock() throws Exception {
        Usuario admin = guardarUsuario("admin@uni.edu", Rol.ADMIN);
        String adminToken = login(admin);
        Usuario prestatario = guardarUsuario("ana@uni.edu", Rol.USUARIO);
        Libro libro = guardarLibro("978-001", "El Principito", 5, 5);

        doThrow(new RuntimeException("Mongo caido"))
                .when(historialRepository).save(any(HistorialPrestamo.class));

        try {
            mockMvc.perform(post("/api/prestamos")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"usuarioId":%d,"libroId":%d}
                                    """.formatted(prestatario.getId(), libro.getId())))
                    .andExpect(status().is5xxServerError());
        } finally {
            org.mockito.Mockito.clearInvocations(historialRepository);
        }

        assertTrue(prestamoRepository.findAll().isEmpty());
        assertEquals(5, libroRepository.findById(libro.getId()).orElseThrow().getStockDisponible());
    }

    private Usuario guardarUsuario(String email, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Test");
        usuario.setApellido("User");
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
}
