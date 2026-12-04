package com.tecsolutions.Veterinaria;

import com.tecsolutions.Veterinaria.model.Cliente;
import com.tecsolutions.Veterinaria.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StandaloneSqlScriptIntegrationTests {

    private static final String TEST_JWT_SECRET = "test-only-jwt-signing-key-sirbull-vet-2026-minimum-32-bytes";

    private static Path resolveSqlScriptPath() {
        Path fromBackendDir = Path.of("..", "database", "sirbull_veterinaria.sql").normalize();
        if (Files.exists(fromBackendDir)) {
            return fromBackendDir;
        }
        return Path.of("database", "sirbull_veterinaria.sql").normalize();
    }

    @Test
    void standaloneSqlScriptPassesHibernateValidateSeedsDemoDataAndAuthenticatesAdmin() throws Exception {
        Path scriptPath = resolveSqlScriptPath();
        assertTrue(Files.isRegularFile(scriptPath), "Expected standalone SQL script at: " + scriptPath.toAbsolutePath());

        boolean hasReportingSelect = Files.readAllLines(scriptPath, StandardCharsets.UTF_8).stream()
                .map(String::trim)
                .anyMatch(line -> line.toUpperCase().startsWith("SELECT "));
        assertFalse(hasReportingSelect, "Standalone SQL script must contain DDL + seed INSERTs only, no reporting SELECT queries");

        String dbUrl = "jdbc:h2:mem:standalone_sql_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(dbUrl, "root", "root")) {
            ScriptUtils.executeSqlScript(
                    connection,
                    new EncodedResource(new FileSystemResource(scriptPath), StandardCharsets.UTF_8)
            );
        }

        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.SERVLET)
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + dbUrl,
                        "--spring.datasource.username=root",
                        "--spring.datasource.password=root",
                        "--spring.jpa.hibernate.ddl-auto=validate",
                        "--app.seed.enabled=false",
                        "--jwt.secret=" + TEST_JWT_SECRET
                )) {

            assertEquals("validate", ctx.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"));
            assertEquals("false", ctx.getEnvironment().getProperty("app.seed.enabled"));

            UsuarioRepository usuarioRepo = ctx.getBean(UsuarioRepository.class);
            ClienteRepository clienteRepo = ctx.getBean(ClienteRepository.class);
            MascotaRepository mascotaRepo = ctx.getBean(MascotaRepository.class);
            ProveedorRepository proveedorRepo = ctx.getBean(ProveedorRepository.class);
            CitaRepository citaRepo = ctx.getBean(CitaRepository.class);
            ExamenAuxiliarRepository examenRepo = ctx.getBean(ExamenAuxiliarRepository.class);
            CategoriaRepository categoriaRepo = ctx.getBean(CategoriaRepository.class);
            FamiliaRepository familiaRepo = ctx.getBean(FamiliaRepository.class);
            MarcaRepository marcaRepo = ctx.getBean(MarcaRepository.class);
            ProductoRepository productoRepo = ctx.getBean(ProductoRepository.class);
            StockAlmacenRepository stockRepo = ctx.getBean(StockAlmacenRepository.class);

            assertEquals(5, usuarioRepo.count());
            assertEquals(2, clienteRepo.count());
            assertEquals(5, mascotaRepo.count());
            assertEquals(1, proveedorRepo.count());
            assertEquals(2, citaRepo.count());
            assertEquals(8, examenRepo.count());
            assertTrue(categoriaRepo.count() > 0);
            assertTrue(familiaRepo.count() > 0);
            assertTrue(marcaRepo.count() > 0);
            assertEquals(49, productoRepo.count());
            assertEquals(49, stockRepo.count());

            // Verify identity sequences were restarted past seeded IDs
            Cliente nuevoCliente = new Cliente();
            nuevoCliente.setDni("44556677");
            nuevoCliente.setNombre("Ana Secuencia");
            nuevoCliente.setTelefono("988776655");
            nuevoCliente.setEmail("ana.secuencia@example.com");
            Cliente savedCliente = clienteRepo.saveAndFlush(nuevoCliente);
            assertNotNull(savedCliente.getId());
            assertTrue(savedCliente.getId() > 2, "Generated cliente ID must not collide with seeded IDs");

            // Verify POST /token with seeded admin credentials returns a valid JWT
            MockMvc mockMvc = MockMvcBuilders
                    .webAppContextSetup((WebApplicationContext) ctx)
                    .apply(springSecurity())
                    .build();

            MvcResult tokenResult = mockMvc.perform(post("/token")
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .param("username", "admin")
                            .param("password", "admin123"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.access_token").isString())
                    .andExpect(jsonPath("$.token_type").value("bearer"))
                    .andReturn();

            String body = tokenResult.getResponse().getContentAsString();
            String tokenPrefix = "\"access_token\":\"";
            int start = body.indexOf(tokenPrefix) + tokenPrefix.length();
            int end = body.indexOf('"', start);
            String jwt = body.substring(start, end);
            assertFalse(jwt.isBlank());

            mockMvc.perform(get("/api/usuarios")
                            .header("Authorization", "Bearer " + jwt))
                    .andExpect(status().isOk());
        }
    }
}
