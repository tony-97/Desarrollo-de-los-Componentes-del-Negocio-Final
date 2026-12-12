package com.edu.sysbiblio;

import com.edu.sysbiblio.model.jpa.Rol;
import com.edu.sysbiblio.model.jpa.Usuario;
import com.edu.sysbiblio.repository.jpa.UsuarioRepository;
import com.edu.sysbiblio.repository.mongo.TokenRevocadoRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.Connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoundationTests {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private TokenRevocadoRepository tokenRevocadoRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	@Qualifier("mysqlTransactionManager")
	private PlatformTransactionManager mysqlTransactionManager;

	@Test
	void contextWiresMysqlAndMongoIndependently() throws Exception {
		assertThat(context.getBean(EntityManagerFactory.class)).isNotNull();
		assertThat(mysqlTransactionManager).isNotNull();
		assertThat(context.getBean(MongoTemplate.class)).isNotNull();

		DataSource dataSource = context.getBean(DataSource.class);
		try (Connection connection = dataSource.getConnection()) {
			assertThat(connection.getMetaData().getDatabaseProductName()).isEqualToIgnoringCase("MySQL");
		}
	}

	@Test
	void swaggerLoadsUnauthenticatedWithBearerScheme() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));

		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Swagger UI")));
	}

	@Test
	void corsPreflightAllowsConfiguredOrigin() throws Exception {
		mockMvc.perform(options("/v3/api-docs")
						.header("Origin", "http://localhost:3000")
						.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
	}

	@Test
	void unknownRouteReturnsStandardizedErrorJson() throws Exception {
		// Sin autenticar: 401 (fail-closed). Autenticado: 404 estandarizado.
		mockMvc.perform(get("/no-existe"))
				.andExpect(status().isUnauthorized());

		Usuario usuario = new Usuario();
		usuario.setNombre("Ana");
		usuario.setApellido("Lopez");
		usuario.setEmail("foundation@uni.edu");
		usuario.setPassword(passwordEncoder.encode("password123"));
		usuario.setRol(Rol.USUARIO);
		usuario.setActivo(true);
		usuario.setFechaRegistro(java.time.LocalDateTime.now());
		usuarioRepository.save(usuario);
		try {
			MvcResult login = mockMvc.perform(post("/api/auth/login")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"email\":\"foundation@uni.edu\",\"password\":\"password123\"}"))
					.andExpect(status().isOk())
					.andReturn();
			String token = JsonPath.read(login.getResponse().getContentAsString(), "$.token");

			mockMvc.perform(get("/no-existe").header("Authorization", "Bearer " + token))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.timestamp").value(notNullValue()))
					.andExpect(jsonPath("$.status").value(404))
					.andExpect(jsonPath("$.error").value("Not Found"))
					.andExpect(jsonPath("$.message").value(notNullValue()))
					.andExpect(jsonPath("$.path").value("/no-existe"))
					.andExpect(jsonPath("$.fieldErrors").isMap());
		} finally {
			tokenRevocadoRepository.deleteAll();
			usuarioRepository.findByEmail("foundation@uni.edu").ifPresent(usuarioRepository::delete);
		}
	}
}
