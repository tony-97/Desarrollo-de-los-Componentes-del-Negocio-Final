package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.PrestamoRepository;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PrestamoRepository prestamoRepository;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Environment environment;

    @BeforeEach
    void limpiar() {
        tokenRevocadoRepository.deleteAll();
        prestamoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void registerCreaUsuarioActivoConRolUSUARIO201() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson("ana@uni.edu", "password123", "U001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.email").value("ana@uni.edu"))
                .andExpect(jsonPath("$.codigoUniversitario").value("U001"))
                .andExpect(jsonPath("$.rol").value("USUARIO"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerDuplicadoEmailOCodigoDevuelve409() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson("ana@uni.edu", "password123", "U001")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson("ana@uni.edu", "password123", "U002")))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson("otra@uni.edu", "password123", "U001")))
                .andExpect(status().isConflict());
    }

    @Test
    void registerInvalidoDevuelve400ConFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"","apellido":"Lopez","email":"no-es-email","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginDevuelveJwtYPerfil200() throws Exception {
        registrar("ana@uni.edu", "password123");

        String token = loginToken("ana@uni.edu", "password123");

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@uni.edu"))
                .andExpect(jsonPath("$.rol").value("USUARIO"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void loginConPasswordIncorrectaOUsuarioInexistenteDevuelve401() throws Exception {
        registrar("ana@uni.edu", "password123");

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credencialesJson("ana@uni.edu", "incorrecta")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credencialesJson("nadie@uni.edu", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginDeUsuarioInactivoDevuelve401() throws Exception {
        Usuario usuario = registrar("ana@uni.edu", "password123");
        usuario.setActivo(false);
        usuarioRepository.save(usuario);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credencialesJson("ana@uni.edu", "password123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioDesactivadoEsRechazadoPorElFiltroCon401() throws Exception {
        Usuario usuario = registrar("ana@uni.edu", "password123");
        String token = loginToken("ana@uni.edu", "password123");

        usuario.setActivo(false);
        usuarioRepository.save(usuario);

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bearerInvalidoEnEndpointsPublicosSeIgnoraYEnProtegidosDevuelve401() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .header("Authorization", "Bearer basura")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson("ana@uni.edu", "password123", "U001")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .header("Authorization", "Bearer basura")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credencialesJson("ana@uni.edu", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer basura"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilSinTokenOConTokenInvalidoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/auth/perfil"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void perfilConTokenExpiradoDevuelve401() throws Exception {
        registrar("ana@uni.edu", "password123");
        String secret = environment.getProperty("app.jwt.secret");
        String tokenExpirado = Jwts.builder()
                .subject("ana@uni.edu")
                .issuedAt(new Date(System.currentTimeMillis() - 7_200_000))
                .expiration(new Date(System.currentTimeMillis() - 3_600_000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)))
                .compact();

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevocaElTokenYElPerfilDevuelve401() throws Exception {
        registrar("ana@uni.edu", "password123");
        String token = loginToken("ana@uni.edu", "password123");

        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCreadoEnDbIniciaSesionYPPerfilMuestraRolAdmin() throws Exception {
        Usuario admin = new Usuario();
        admin.setNombre("Admin");
        admin.setApellido("Root");
        admin.setEmail("admin@uni.edu");
        admin.setPassword(passwordEncoder.encode("admin12345"));
        admin.setRol(Rol.ADMIN);
        admin.setActivo(true);
        admin.setFechaRegistro(LocalDateTime.now());
        usuarioRepository.save(admin);

        String token = loginToken("admin@uni.edu", "admin12345");

        mockMvc.perform(get("/api/auth/perfil").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ADMIN"));
    }

    private Usuario registrar(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson(email, password, null)))
                .andExpect(status().isCreated());
        return usuarioRepository.findByEmail(email).orElseThrow();
    }

    private String loginToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credencialesJson(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private String registroJson(String email, String password, String codigo) {
        String codigoJson = codigo == null ? "null" : "\"" + codigo + "\"";
        return """
                {"nombre":"Ana","apellido":"Lopez","email":"%s","password":"%s","codigoUniversitario":%s}
                """.formatted(email, password, codigoJson);
    }

    private String credencialesJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }
}
