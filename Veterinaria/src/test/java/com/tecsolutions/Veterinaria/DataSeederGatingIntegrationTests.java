package com.tecsolutions.Veterinaria;

import com.tecsolutions.Veterinaria.config.DataSeeder;
import com.tecsolutions.Veterinaria.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DataSeederGatingIntegrationTests {

    private static final String TEST_JWT_SECRET = "test-only-jwt-signing-key-sirbull-vet-2026-minimum-32-bytes";

    private static String uniqueInMemoryH2Url(String prefix) {
        return "jdbc:h2:mem:" + prefix + "_" + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1";
    }

    @Test
    void bootWithSeedDisabledLeavesUsuariosEmptyAndKeepsSeederBeanCallable() {
        String dbUrl = uniqueInMemoryH2Url("seed_disabled");

        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + dbUrl,
                        "--jwt.secret=" + TEST_JWT_SECRET,
                        "--APP_SEED_ENABLED=false"
                )) {

            assertEquals("false", ctx.getEnvironment().getProperty("app.seed.enabled"));

            UsuarioRepository usuarioRepo = ctx.getBean(UsuarioRepository.class);
            MascotaRepository mascotaRepo = ctx.getBean(MascotaRepository.class);
            ProductoRepository productoRepo = ctx.getBean(ProductoRepository.class);
            DataSeeder dataSeeder = ctx.getBean(DataSeeder.class);

            assertEquals(0, usuarioRepo.count(), "Startup seeding must be skipped when app.seed.enabled=false");
            assertNotNull(dataSeeder, "DataSeeder bean must remain registered when startup seeding is disabled");

            dataSeeder.seed();

            assertEquals(5, usuarioRepo.count());
            assertEquals(5, mascotaRepo.count());
            assertEquals(49, productoRepo.count());
        }
    }

    @Test
    void prodProfileDisablesAutomaticStartupSeeding() {
        String dbUrl = uniqueInMemoryH2Url("seed_prod");

        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.profiles.active=prod",
                        "--spring.datasource.url=" + dbUrl,
                        "--jwt.secret=" + TEST_JWT_SECRET
                )) {

            Environment env = ctx.getEnvironment();
            assertEquals("false", env.getProperty("app.seed.enabled"));
            assertEquals(0, ctx.getBean(UsuarioRepository.class).count(),
                    "Prod profile must not seed demo users into an empty database");
            assertNotNull(ctx.getBean(DataSeeder.class));
        }
    }

    @Test
    void bootWithSeedEnabledSeedsDemoDataIdempotentlyAcrossRestarts() {
        String dbUrl = uniqueInMemoryH2Url("seed_enabled_restart");
        String[] args = new String[]{
                "--spring.datasource.url=" + dbUrl,
                "--jwt.secret=" + TEST_JWT_SECRET,
                "--app.seed.enabled=true"
        };

        try (ConfigurableApplicationContext first = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(args)) {

            assertEquals("true", first.getEnvironment().getProperty("app.seed.enabled"));
            assertEquals(5, first.getBean(UsuarioRepository.class).count());
            assertEquals(2, first.getBean(ClienteRepository.class).count());
            assertEquals(5, first.getBean(MascotaRepository.class).count());
            assertEquals(49, first.getBean(ProductoRepository.class).count());
            assertEquals(49, first.getBean(StockAlmacenRepository.class).count());
        }

        try (ConfigurableApplicationContext second = new SpringApplicationBuilder(VeterinariaApplication.class)
                .web(WebApplicationType.NONE)
                .run(args)) {

            UsuarioRepository usuarioRepo = second.getBean(UsuarioRepository.class);
            ClienteRepository clienteRepo = second.getBean(ClienteRepository.class);
            MascotaRepository mascotaRepo = second.getBean(MascotaRepository.class);
            ProductoRepository productoRepo = second.getBean(ProductoRepository.class);
            StockAlmacenRepository stockRepo = second.getBean(StockAlmacenRepository.class);

            assertEquals(5, usuarioRepo.count());
            assertEquals(2, clienteRepo.count());
            assertEquals(5, mascotaRepo.count());
            assertEquals(49, productoRepo.count());
            assertEquals(49, stockRepo.count());

            second.getBean(DataSeeder.class).seed();

            assertEquals(5, usuarioRepo.count());
            assertEquals(2, clienteRepo.count());
            assertEquals(5, mascotaRepo.count());
            assertEquals(49, productoRepo.count());
            assertEquals(49, stockRepo.count());
        }
    }
}
