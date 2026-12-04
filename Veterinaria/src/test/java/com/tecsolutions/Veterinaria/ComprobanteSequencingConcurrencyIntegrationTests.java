package com.tecsolutions.Veterinaria;

import com.tecsolutions.Veterinaria.dto.DetalleVentaCreateDTO;
import com.tecsolutions.Veterinaria.dto.VentaCreateDTO;
import com.tecsolutions.Veterinaria.model.*;
import com.tecsolutions.Veterinaria.repository.*;
import com.tecsolutions.Veterinaria.security.JwtUtil;
import com.tecsolutions.Veterinaria.security.RateLimitingFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
public class ComprobanteSequencingConcurrencyIntegrationTests {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private StockAlmacenRepository stockAlmacenRepository;

    @Autowired
    private MovimientoStockRepository movimientoStockRepository;

    @Autowired
    private DetalleVentaRepository detalleVentaRepository;

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private ComprobanteSeqRepository comprobanteSeqRepository;

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RateLimitingFilter rateLimitingFilter;

    @Autowired
    private ObjectMapper objectMapper;

    private Usuario recepUser;
    private Cliente cliente;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        rateLimitingFilter.reset();
        cleanDatabase();

        recepUser = usuarioRepository.save(
                new Usuario(null, "recep_seq", passwordEncoder.encode("recep123"), RolEnum.RECEPCIONISTA, true, "recep_seq@sirbull.pe")
        );

        cliente = new Cliente();
        cliente.setDni("44556677");
        cliente.setNombre("Cliente Concurrencia");
        cliente.setTelefono("999888777");
        cliente = clienteRepository.save(cliente);
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    private void cleanDatabase() {
        pagoRepository.deleteAll();
        citaRepository.deleteAll();
        mascotaRepository.deleteAll();
        detalleVentaRepository.deleteAll();
        ventaRepository.deleteAll();
        comprobanteSeqRepository.deleteAll();
        movimientoStockRepository.deleteAll();
        stockAlmacenRepository.deleteAll();
        productoRepository.deleteAll();
        auditoriaRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    private Producto crearProductoDisponible(String sku, String nombre, double precio, int stock) {
        Producto prod = new Producto();
        prod.setSku(sku);
        prod.setNombre(nombre);
        prod.setPrecio(precio);
        prod.setStock(stock);
        prod.setEstadoAlmacen(EstadoAlmacen.DISPONIBLE);
        prod = productoRepository.save(prod);
        stockAlmacenRepository.save(new StockAlmacen(null, prod, "Disponible", stock));
        return prod;
    }

    @Test
    @DisplayName("Concurrent POST /api/ventas on BA64 generates sequential, non-duplicated receipt numbers")
    void concurrentVentasOnSameSeriesProduceSequentialUniqueReceipts() throws Exception {
        int threads = 8;
        List<Producto> productos = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            productos.add(crearProductoDisponible("SEQ-PROD-" + i, "Producto Seq " + i, 25.0, 10));
        }

        String token = jwtUtil.generateToken(recepUser.getUsername(), recepUser.getRol().getValue());
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);

        try {
            List<Callable<MvcResult>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final Long productoId = productos.get(i).getId();
                final String dni = String.format("100000%02d", i);
                tasks.add(() -> {
                    VentaCreateDTO dto = VentaCreateDTO.builder()
                            .clienteId(cliente.getId())
                            .metodoPago("Efectivo")
                            .tipoComprobante("Boleta")
                            .documentoFiscal(dni)
                            .detalles(List.of(DetalleVentaCreateDTO.builder()
                                    .productoId(productoId)
                                    .cantidad(1)
                                    .precioUnitario(25.0)
                                    .build()))
                            .build();
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return mockMvc.perform(post("/api/ventas")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(dto)))
                            .andReturn();
                });
            }

            List<Future<MvcResult>> futures = tasks.stream().map(pool::submit).toList();
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            Set<String> comprobantes = new TreeSet<>();
            for (Future<MvcResult> future : futures) {
                MvcResult res = future.get(15, TimeUnit.SECONDS);
                assertEquals(200, res.getResponse().getStatus(),
                        "Expected 200 OK but got " + res.getResponse().getStatus() + ": " + res.getResponse().getContentAsString());
                JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
                assertEquals("BA64", json.get("serie").asText());
                comprobantes.add(json.get("comprobante").asText());
            }

            assertEquals(threads, comprobantes.size(), "Expected " + threads + " distinct comprobantes, got: " + comprobantes);
            for (int i = 1; i <= threads; i++) {
                String expected = String.format("BA64-%010d", i);
                assertTrue(comprobantes.contains(expected), "Missing correlative " + expected + " in " + comprobantes);
            }
            ComprobanteSeq seq = comprobanteSeqRepository.findBySerie("BA64").orElseThrow();
            assertEquals(threads, seq.getUltimoNumero());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Concurrent mixed POST /api/ventas and POST /api/pagos/{id}/procesar on same series serialize without duplicates or gaps")
    void concurrentMixedVentasAndPagosProduceSequentialUniqueReceipts() throws Exception {
        int ventaCount = 4;
        int pagoCount = 4;
        int totalRequests = ventaCount + pagoCount;

        Mascota mascota = new Mascota();
        mascota.setNombre("MaxSeq");
        mascota.setEspecie("Perro");
        mascota.setPropietario(cliente);
        mascota = mascotaRepository.save(mascota);

        List<Producto> productos = new ArrayList<>();
        for (int i = 0; i < ventaCount; i++) {
            productos.add(crearProductoDisponible("MIX-PROD-" + i, "Producto Mix " + i, 30.0, 10));
        }

        List<Long> pagoIds = new ArrayList<>();
        LocalDateTime baseTime = LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);
        for (int i = 0; i < pagoCount; i++) {
            Cita cita = citaRepository.save(new Cita(
                    null,
                    baseTime.plusHours(i),
                    "Control " + i,
                    "Consulta médica",
                    EstadoCita.PENDIENTE,
                    null,
                    mascota,
                    null,
                    null,
                    null
            ));
            Pago pago = new Pago();
            pago.setCita(cita);
            pago.setMonto(30.0);
            pago.setMetodo("YAPE");
            pago.setEstado("PENDIENTE");
            pago.setReferencia("REF-MIX-" + i);
            pago.setTipoComprobante("Factura");
            pago.setDocumentoFiscal("20123456789");
            pago = pagoRepository.save(pago);
            pagoIds.add(pago.getId());
        }

        Usuario adminUser = usuarioRepository.save(
                new Usuario(null, "admin_seq", passwordEncoder.encode("admin123"), RolEnum.ADMIN, true, "admin_seq@sirbull.pe")
        );
        String adminToken = jwtUtil.generateToken(adminUser.getUsername(), adminUser.getRol().getValue());
        String recepToken = jwtUtil.generateToken(recepUser.getUsername(), recepUser.getRol().getValue());

        CountDownLatch ready = new CountDownLatch(totalRequests);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(totalRequests);

        try {
            List<Callable<MvcResult>> tasks = new ArrayList<>();
            for (int i = 0; i < ventaCount; i++) {
                final Long productoId = productos.get(i).getId();
                tasks.add(() -> {
                    VentaCreateDTO dto = VentaCreateDTO.builder()
                            .clienteId(cliente.getId())
                            .metodoPago("Tarjeta")
                            .tipoComprobante("Factura")
                            .documentoFiscal("20123456789")
                            .detalles(List.of(DetalleVentaCreateDTO.builder()
                                    .productoId(productoId)
                                    .cantidad(1)
                                    .precioUnitario(30.0)
                                    .build()))
                            .build();
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return mockMvc.perform(post("/api/ventas")
                                    .header("Authorization", "Bearer " + recepToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(dto)))
                            .andReturn();
                });
            }

            for (Long pagoId : pagoIds) {
                tasks.add(() -> {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return mockMvc.perform(post("/api/pagos/" + pagoId + "/procesar")
                                    .header("Authorization", "Bearer " + adminToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(Map.of("success", true))))
                            .andReturn();
                });
            }

            List<Future<MvcResult>> futures = tasks.stream().map(pool::submit).toList();
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            Set<String> comprobantes = new TreeSet<>();
            for (Future<MvcResult> future : futures) {
                MvcResult res = future.get(15, TimeUnit.SECONDS);
                assertEquals(200, res.getResponse().getStatus(),
                        "Expected 200 OK but got " + res.getResponse().getStatus() + ": " + res.getResponse().getContentAsString());
                JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
                assertEquals("FA64", json.get("serie").asText());
                comprobantes.add(json.get("comprobante").asText());
            }

            assertEquals(totalRequests, comprobantes.size(), "Expected " + totalRequests + " distinct FA64 comprobantes, got: " + comprobantes);
            for (int i = 1; i <= totalRequests; i++) {
                String expected = String.format("FA64-%010d", i);
                assertTrue(comprobantes.contains(expected), "Missing correlative " + expected + " in " + comprobantes);
            }
            ComprobanteSeq seq = comprobanteSeqRepository.findBySerie("FA64").orElseThrow();
            assertEquals(totalRequests, seq.getUltimoNumero());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Database enforces unique (serie, numero) on ventas and pagos while allowing multiple null receipts on pagos")
    void uniqueSerieNumeroConstraintsEnforcedOnVentasAndPagos() {
        Venta v1 = new Venta();
        v1.setCliente(cliente);
        v1.setUsuario(recepUser);
        v1.setSerie("BA64");
        v1.setNumero("0000000999");
        ventaRepository.saveAndFlush(v1);

        Venta v2 = new Venta();
        v2.setCliente(cliente);
        v2.setUsuario(recepUser);
        v2.setSerie("BA64");
        v2.setNumero("0000000999");
        assertThrows(DataIntegrityViolationException.class, () -> ventaRepository.saveAndFlush(v2));

        // Multiple pending/failed pagos with null (serie, numero) must still be permitted
        Pago pNull1 = new Pago();
        pNull1.setEstado("PENDIENTE");
        pNull1.setReferencia("NULL-1");
        pagoRepository.saveAndFlush(pNull1);

        Pago pNull2 = new Pago();
        pNull2.setEstado("FALLIDO");
        pNull2.setReferencia("NULL-2");
        pagoRepository.saveAndFlush(pNull2);

        Pago p1 = new Pago();
        p1.setEstado("COMPLETADO");
        p1.setReferencia("UNIQ-1");
        p1.setSerie("BA64");
        p1.setNumero("0000000888");
        pagoRepository.saveAndFlush(p1);

        Pago p2 = new Pago();
        p2.setEstado("COMPLETADO");
        p2.setReferencia("UNIQ-2");
        p2.setSerie("BA64");
        p2.setNumero("0000000888");
        assertThrows(DataIntegrityViolationException.class, () -> pagoRepository.saveAndFlush(p2));
    }
}
