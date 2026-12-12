package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.time.LocalDateTime;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LibroExternoRestTemplateTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockRestServiceServer server;
    private String token;

    @BeforeEach
    void preparar() throws Exception {
        tokenRevocadoRepository.deleteAll();
        usuarioRepository.deleteAll();
        token = crearYLoguear();
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @Test
    void isbnExitoso200MapeaCamposOpenLibrary() throws Exception {
        String json = """
                {"isbn_13":["9780134685991"],"title":"Effective Java","publish_date":"2017","number_of_pages":416,"publishers":["Addison-Wesley Professional"]}
                """;
        server.expect(requestTo("https://openlibrary.org/isbn/9780134685991.json"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/api/libros/externos/isbn/9780134685991")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").value("9780134685991"))
                .andExpect(jsonPath("$.titulo").value("Effective Java"))
                .andExpect(jsonPath("$.fechaPublicacion").value("2017"))
                .andExpect(jsonPath("$.numeroPaginas").value(416))
                .andExpect(jsonPath("$.publishers[0]").value("Addison-Wesley Professional"));
        server.verify();
    }

    @Test
    void isbnDesconocidoUpstream404Devuelve404() throws Exception {
        server.expect(requestTo("https://openlibrary.org/isbn/0000000000.json"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/libros/externos/isbn/0000000000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/libros/externos/isbn/0000000000"));
        server.verify();
    }

    @Test
    void upstream500Devuelve502() throws Exception {
        server.expect(requestTo("https://openlibrary.org/isbn/9780134685991.json"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        mockMvc.perform(get("/api/libros/externos/isbn/9780134685991")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502));
    }

    @Test
    void timeoutDevuelve504() throws Exception {
        server.expect(requestTo("https://openlibrary.org/isbn/9780134685991.json"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        mockMvc.perform(get("/api/libros/externos/isbn/9780134685991")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.status").value(504));
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/libros/externos/isbn/9780134685991"))
                .andExpect(status().isUnauthorized());
    }

    private String crearYLoguear() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setNombre("Test");
        usuario.setApellido("User");
        usuario.setEmail("ana@uni.edu");
        usuario.setPassword(passwordEncoder.encode("password123"));
        usuario.setRol(Rol.USUARIO);
        usuario.setActivo(true);
        usuario.setFechaRegistro(LocalDateTime.now());
        usuarioRepository.save(usuario);

        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@uni.edu\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }
}
