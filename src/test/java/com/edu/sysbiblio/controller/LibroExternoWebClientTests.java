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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LibroExternoWebClientTests {

    private static final AtomicReference<ExchangeFunction> STUB = new AtomicReference<>();

    @TestConfiguration
    static class WebClientStubConfig {
        @Bean
        @Primary
        WebClient webClientStub() {
            return WebClient.builder()
                    .baseUrl("https://www.googleapis.com/books/v1")
                    .exchangeFunction(request -> STUB.get().exchange(request))
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String token;

    @BeforeEach
    void preparar() throws Exception {
        tokenRevocadoRepository.deleteAll();
        usuarioRepository.deleteAll();
        token = crearYLoguear();
    }

    @Test
    void buscarExitoso200MapeaListaGoogleBooks() throws Exception {
        String json = """
                {"items":[{"id":"abc1","volumeInfo":{"title":"Effective Java","authors":["Joshua Bloch"],"publisher":"Addison-Wesley","publishedDate":"2018-01-06","description":"Best practices"}},{"id":"def2","volumeInfo":{"title":"Java Concurrency in Practice","authors":["Brian Goetz"],"publisher":"Addison-Wesley","publishedDate":"2006","description":"Concurrency"}}]}
                """;
        STUB.set(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(json)
                .build()));

        mockMvc.perform(get("/api/libros/externos/buscar").param("q", "Effective Java")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("abc1"))
                .andExpect(jsonPath("$[0].titulo").value("Effective Java"))
                .andExpect(jsonPath("$[0].autores[0]").value("Joshua Bloch"))
                .andExpect(jsonPath("$[0].editorial").value("Addison-Wesley"))
                .andExpect(jsonPath("$[0].fechaPublicacion").value("2018-01-06"))
                .andExpect(jsonPath("$[0].descripcion").value("Best practices"))
                .andExpect(jsonPath("$[1].titulo").value("Java Concurrency in Practice"));
    }

    @Test
    void upstream500Devuelve502() throws Exception {
        STUB.set(request -> Mono.just(ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build()));

        mockMvc.perform(get("/api/libros/externos/buscar").param("q", "Effective Java")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502));
    }

    @Test
    void timeoutDevuelve504() throws Exception {
        STUB.set(request -> Mono.error(new TimeoutException("timed out")));

        mockMvc.perform(get("/api/libros/externos/buscar").param("q", "Effective Java")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.status").value(504));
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
