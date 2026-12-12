package com.edu.sysbiblio.controller;

import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsuarioTests {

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

    @BeforeEach
    void limpiar() {
        tokenRevocadoRepository.deleteAll();
        prestamoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    void adminListaActivosYObtienePorId200SinPassword() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", null);
        crearPorApi(token, "Luis", "luis@uni.edu", "USUARIO", null);

        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mockMvc.perform(get("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@uni.edu"))
                .andExpect(jsonPath("$.rol").value("USUARIO"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void obtenerInexistenteDevuelve404() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(get("/api/usuarios/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void adminCreaUsuariosConAmbosRoles201ConPasswordHasheado() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearJson("Beto", "beto@uni.edu", "password123", "U100", "ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());

        Usuario beto = usuarioRepository.findByEmail("beto@uni.edu").orElseThrow();
        assertThat(beto.getPassword()).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", beto.getPassword())).isTrue();

        crearPorApi(token, "Cata", "cata@uni.edu", "USUARIO", "U101");
        assertThat(usuarioRepository.findByEmail("cata@uni.edu").orElseThrow().getRol())
                .isEqualTo(Rol.USUARIO);
    }

    @Test
    void crearDuplicadoEmailOCodigoDevuelve409() throws Exception {
        String token = tokenAdmin();
        crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", "U001");

        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearJson("Otra", "ana@uni.edu", "password123", "U002", "USUARIO")))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearJson("Otra", "otra@uni.edu", "password123", "U001", "ADMIN")))
                .andExpect(status().isConflict());
    }

    @Test
    void crearInvalidoDevuelve400() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"","apellido":"Lopez","email":"no-es-email","password":"","rol":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.rol").exists());
    }

    @Test
    void adminActualizaDatosRolYPassword200() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", "U001");

        mockMvc.perform(put("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Anita","apellido":"Paz","email":"anita@uni.edu","password":"nueva12345","codigoUniversitario":"U200","rol":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Anita"))
                .andExpect(jsonPath("$.email").value("anita@uni.edu"))
                .andExpect(jsonPath("$.codigoUniversitario").value("U200"))
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist());

        loginToken("anita@uni.edu", "nueva12345");
    }

    @Test
    void actualizarSinPasswordConservaLaClaveAnterior() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", null);

        mockMvc.perform(put("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Anita","apellido":"Lopez","email":"ana@uni.edu","rol":"USUARIO"}
                                """))
                .andExpect(status().isOk());

        loginToken("ana@uni.edu", "password123");
    }

    @Test
    void actualizarInexistente404YDuplicado409() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", "U001");
        crearPorApi(token, "Luis", "luis@uni.edu", "USUARIO", "U002");

        mockMvc.perform(put("/api/usuarios/999999").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(actualizarJson("ana@uni.edu", "U001")))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(actualizarJson("luis@uni.edu", "U001")))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(actualizarJson("ana@uni.edu", "U002")))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarEsSoftDelete204YQuedaInactivo() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", null);

        mockMvc.perform(delete("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        Usuario eliminado = usuarioRepository.findById(ana.getId()).orElseThrow();
        assertThat(eliminado.isActivo()).isFalse();

        // La lista incluye a todos, tambien al recién desactivado
        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@uni.edu","password":"password123"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/usuarios/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void porRolFiltraSoloActivosDeEseRol() throws Exception {
        String token = tokenAdmin();
        crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", null);
        Usuario inactivo = crearPorApi(token, "Ina", "ina@uni.edu", "USUARIO", null);
        inactivo.setActivo(false);
        usuarioRepository.save(inactivo);

        mockMvc.perform(get("/api/usuarios/por-rol").param("rol", "USUARIO")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("ana@uni.edu"));

        mockMvc.perform(get("/api/usuarios/por-rol").param("rol", "ADMIN")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].rol").value("ADMIN"));
    }

    @Test
    void buscarPorNombreApellidoOEmailSubstring() throws Exception {
        String token = tokenAdmin();
        crearPorApi(token, "Ana Maria", "ana@uni.edu", "USUARIO", null);
        crearPorApi(token, "Luis", "luis@otra.edu", "USUARIO", null);

        mockMvc.perform(get("/api/usuarios/buscar").param("q", "ana")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("ana@uni.edu"));

        mockMvc.perform(get("/api/usuarios/buscar").param("q", "LUIS")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("luis@otra.edu"));

        mockMvc.perform(get("/api/usuarios/buscar").param("q", "otra.edu")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void listaYBuscarIncluyenInactivosPeroPorRolLosExcluye() throws Exception {
        String token = tokenAdmin();
        Usuario inactivo = crearPorApi(token, "Ina", "ina@uni.edu", "USUARIO", null);
        inactivo.setActivo(false);
        usuarioRepository.save(inactivo);

        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].email").value(org.hamcrest.Matchers.hasItem("ina@uni.edu")));

        mockMvc.perform(get("/api/usuarios/buscar").param("q", "ina@uni.edu")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("ina@uni.edu"))
                .andExpect(jsonPath("$[0].activo").value(false));

        mockMvc.perform(get("/api/usuarios/por-rol").param("rol", "USUARIO")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void usuarioComunRecibe403EnTodosLosEndpoints() throws Exception {
        String token = tokenAdmin();
        Usuario ana = crearPorApi(token, "Ana", "ana@uni.edu", "USUARIO", null);
        String tokenUsuario = loginToken("ana@uni.edu", "password123");

        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/usuarios/por-rol").param("rol", "USUARIO")
                        .header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/usuarios/buscar").param("q", "ana")
                        .header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + tokenUsuario)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearJson("Eve", "eve@uni.edu", "password123", null, "ADMIN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + tokenUsuario)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(actualizarJson("ana@uni.edu", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/usuarios/" + ana.getId()).header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    private String tokenAdmin() throws Exception {
        Usuario admin = new Usuario();
        admin.setNombre("Admin");
        admin.setApellido("Root");
        admin.setEmail("admin@uni.edu");
        admin.setPassword(passwordEncoder.encode("admin12345"));
        admin.setRol(Rol.ADMIN);
        admin.setActivo(true);
        admin.setFechaRegistro(LocalDateTime.now());
        usuarioRepository.save(admin);
        return loginToken("admin@uni.edu", "admin12345");
    }

    private Usuario crearPorApi(String token, String nombre, String email, String rol, String codigo)
            throws Exception {
        mockMvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crearJson(nombre, email, "password123", codigo, rol)))
                .andExpect(status().isCreated());
        return usuarioRepository.findByEmail(email).orElseThrow();
    }

    private String loginToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private String crearJson(String nombre, String email, String password, String codigo, String rol) {
        String codigoJson = codigo == null ? "null" : "\"" + codigo + "\"";
        return """
                {"nombre":"%s","apellido":"Lopez","email":"%s","password":"%s","codigoUniversitario":%s,"rol":"%s"}
                """.formatted(nombre, email, password, codigoJson, rol);
    }

    private String actualizarJson(String email, String codigo) {
        String codigoJson = codigo == null ? "null" : "\"" + codigo + "\"";
        return """
                {"nombre":"Ana","apellido":"Lopez","email":"%s","codigoUniversitario":%s,"rol":"USUARIO"}
                """.formatted(email, codigoJson);
    }
}
