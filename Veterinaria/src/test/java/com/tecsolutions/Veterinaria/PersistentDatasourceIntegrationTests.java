package com.tecsolutions.Veterinaria;

import com.tecsolutions.Veterinaria.model.Cliente;
import com.tecsolutions.Veterinaria.model.Mascota;
import com.tecsolutions.Veterinaria.repository.ClienteRepository;
import com.tecsolutions.Veterinaria.repository.MascotaRepository;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PersistentDatasourceIntegrationTests {

    private static final String TEST_JWT_SECRET = "test-only-jwt-signing-key-sirbull-vet-2026-minimum-32-bytes";

    @Autowired
    private Environment environment;

    @Test
    void testContextUsesIsolatedInMemoryH2WithoutCreatingLocalDataDirectory() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertNotNull(datasourceUrl);
        assertTrue(
                datasourceUrl.startsWith("jdbc:h2:mem:idat_proyecto_db_test"),
                "Test suite must use isolated in-memory H2, got: " + datasourceUrl
        );
        assertNull(environment.getProperty("spring.datasource.driverClassName"));
        assertNull(environment.getProperty("spring.datasource.driver-class-name"));
        assertNull(environment.getProperty("spring.jpa.database-platform"));
        assertEquals("false", environment.getProperty("spring.h2.console.enabled"));
        assertFalse(Files.exists(Path.of("data")), "Normal test runs must not create a persistent ./data directory");
    }

    @Test
    void runtimePropertiesDefaultToPersistentFileBackedH2WithEnvPlaceholdersAndAutoDetection() throws Exception {
        Properties props = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));

        assertEquals(
                "${SPRING_DATASOURCE_URL:jdbc:h2:file:./data/idat_proyecto_db;AUTO_SERVER=TRUE}",
                props.getProperty("spring.datasource.url")
        );
        assertEquals("${SPRING_DATASOURCE_USERNAME:root}", props.getProperty("spring.datasource.username"));
        assertEquals("${SPRING_DATASOURCE_PASSWORD:root}", props.getProperty("spring.datasource.password"));
        assertNull(props.getProperty("spring.datasource.driverClassName"));
        assertNull(props.getProperty("spring.datasource.driver-class-name"));
        assertNull(props.getProperty("spring.jpa.database-platform"));
        assertEquals("false", props.getProperty("spring.h2.console.enabled"));
    }

    @Test
    void persistsClienteAndMascotaAcrossFullContextRestartWithoutDuplicatingDemoData(@TempDir Path tempDir) {
        String dbFilePrefix = tempDir.resolve("idat_proyecto_db").toAbsolutePath().toString().replace('\\', '/');
        String fileUrl = "jdbc:h2:file:" + dbFilePrefix + ";AUTO_SERVER=TRUE";
        String[] bootArgs = new String[]{
                "--spring.config.location=classpath:/application.properties",
                "--SPRING_DATASOURCE_URL=" + fileUrl,
                "--jwt.secret=" + TEST_JWT_SECRET
        };

        long initialUsuarioCount;
        long initialClienteCount;
        long initialMascotaCount;

        try (ConfigurableApplicationContext firstContext = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(bootArgs)) {

            Environment firstEnv = firstContext.getEnvironment();
            assertEquals(fileUrl, firstEnv.getProperty("spring.datasource.url"));
            assertNull(firstEnv.getProperty("spring.datasource.driverClassName"));
            assertNull(firstEnv.getProperty("spring.jpa.database-platform"));

            UsuarioRepository usuarioRepo = firstContext.getBean(UsuarioRepository.class);
            ClienteRepository clienteRepo = firstContext.getBean(ClienteRepository.class);
            MascotaRepository mascotaRepo = firstContext.getBean(MascotaRepository.class);

            initialUsuarioCount = usuarioRepo.count();
            initialClienteCount = clienteRepo.count();
            initialMascotaCount = mascotaRepo.count();
            assertTrue(initialUsuarioCount > 0, "Expected DataSeeder to populate initial demo users");

            Cliente nuevoCliente = new Cliente();
            nuevoCliente.setDni("99887766");
            nuevoCliente.setNombre("Carlos Persistencia");
            nuevoCliente.setTelefono("911222333");
            nuevoCliente.setEmail("carlos.persist@example.com");
            nuevoCliente = clienteRepo.saveAndFlush(nuevoCliente);

            Mascota nuevaMascota = new Mascota();
            nuevaMascota.setNombre("Boby");
            nuevaMascota.setEspecie("Perro");
            nuevaMascota.setRaza("Beagle");
            nuevaMascota.setFechaNacimiento(LocalDate.of(2023, 4, 10));
            nuevaMascota.setPropietario(nuevoCliente);
            mascotaRepo.saveAndFlush(nuevaMascota);
        }

        assertTrue(
                Files.exists(tempDir.resolve("idat_proyecto_db.mv.db")),
                "Expected persistent H2 database file to exist on disk after shutdown"
        );

        try (ConfigurableApplicationContext secondContext = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(bootArgs)) {

            UsuarioRepository usuarioRepo = secondContext.getBean(UsuarioRepository.class);
            ClienteRepository clienteRepo = secondContext.getBean(ClienteRepository.class);
            MascotaRepository mascotaRepo = secondContext.getBean(MascotaRepository.class);

            assertEquals(initialUsuarioCount, usuarioRepo.count(), "Restart must not duplicate seeded demo users");
            assertEquals(initialClienteCount + 1, clienteRepo.count());
            assertEquals(initialMascotaCount + 1, mascotaRepo.count());

            Cliente persistedCliente = clienteRepo.findByDni("99887766").orElseThrow();
            assertEquals("Carlos Persistencia", persistedCliente.getNombre());

            List<Mascota> persistedMascotas = mascotaRepo.findByPropietarioId(persistedCliente.getId());
            assertEquals(1, persistedMascotas.size());
            assertEquals("Boby", persistedMascotas.get(0).getNombre());
            assertEquals("Beagle", persistedMascotas.get(0).getRaza());
        }
    }
}
