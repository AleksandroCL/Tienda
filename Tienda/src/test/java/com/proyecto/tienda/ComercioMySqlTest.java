package com.proyecto.tienda;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.proyecto.tienda.config.CatalogoDemo;
import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.model.Usuario;
import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.repository.RolRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import java.security.SecureRandom;
import org.springframework.dao.DataIntegrityViolationException;
import com.proyecto.tienda.service.PedidoService;
import com.proyecto.tienda.service.ReporteVentasService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.profiles.active=test", "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=", "app.bootstrap.demo.enabled=false", "logging.level.root=INFO"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "GAMEHUB_TEST_DB_URL", matches = ".+")
class ComercioMySqlTest {
    private static final String PASSWORD = "Prueba!2026";
    private static final String CLIENTE = "compras@gamehub.test";
    private static final String OTRO = "otro@gamehub.test";
    private static final String ADMIN = "admin-compras@gamehub.test";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired RolRepository roles;
    @Autowired JuegoRepository juegos;
    @Autowired CatalogoDemo catalogoDemo;
    @Autowired PasswordEncoder passwords;
    @Autowired PedidoService pedidos;
    @Autowired ReporteVentasService reportes;
    @MockitoSpyBean SecureRandom aleatorio;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        GameHubMySqlTest.mysql(properties);
    }

    @BeforeEach
    void datos() {
        limpiar();
        crear(CLIENTE, "USER");
        crear(OTRO, "USER");
        crear(ADMIN, "ADMIN");
    }

    @AfterEach
    void limpiar() {
        for (String tabla : new String[]{"licencias_digitales", "pagos", "detalle_pedido", "pedidos", "tokens_recuperacion"}) {
            jdbc.update("DELETE FROM " + tabla);
        }
        juegos.deleteAll();
        usuarios.deleteAll();
    }

    @Test
    void actualizaSoloLosJuegosInicialesIntactosSinPedidos() {
        long intacto = juegoAnterior("Bastión Estelar",
                "Construye y defiende colonias en una campaña de estrategia.", "59.90", 3, "Estrategia", "PC");
        long reservado = juegoAnterior("Última Señal",
                "Investiga una estación perdida antes de que caiga la noche.", "49.90", 2,
                "Terror", "PC", "PlayStation 4");
        long editado = juegoAnterior("Circuito Cenital", "Descripción editada por el administrador.",
                "69.90", 12, "Acción", "Xbox One");
        long personalizado = juego(5);
        pedidos.preparar(id(CLIENTE), Map.of(reservado, 1));

        catalogoDemo.cargar();

        var actualizado = juegos.findById(intacto).orElseThrow();
        assertEquals("Resident Evil Requiem", actualizado.getTitulo());
        assertEquals("/img/juegos/resident-evil-requiem.jpg", actualizado.getImagenUrl());
        assertEquals("Última Señal", juegos.findById(reservado).orElseThrow().getTitulo());
        assertEquals("Descripción editada por el administrador.", juegos.findById(editado).orElseThrow().getDescripcion());
        assertEquals("Juego QA", juegos.findById(personalizado).orElseThrow().getTitulo());
        assertEquals(1, total("detalle_pedido"));
        assertEquals(13, juegos.count());

        catalogoDemo.cargar();
        assertEquals(13, juegos.count());
    }

    @Test
    void compraCompletaPorMvcEntregaUnCodigoPorUnidadYProtegeSuVisibilidad() throws Exception {
        long juego = juego(5);
        var cliente = login(CLIENTE);
        var otro = login(OTRO);
        var admin = login(ADMIN);
        mvc.perform(post("/carrito/agregar/{id}", juego).session(cliente).with(csrf())).andExpect(redirectedUrl("/carrito"));
        mvc.perform(post("/carrito/aumentar/{id}", juego).session(cliente).with(csrf())).andExpect(redirectedUrl("/carrito"));
        String pagoUrl = mvc.perform(post("/pedidos/revisar").session(cliente).with(csrf()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getHeader("Location");
        assertNotNull(pagoUrl);
        String pedidoUrl = pagoUrl.replace("/pago", "");
        mvc.perform(get(pagoUrl).session(cliente)).andExpect(status().isOk())
                .andExpect(content().string(containsString("CREDITO_PRUEBA")))
                .andExpect(content().string(containsString("Utiliza una tarjeta de prueba. No se realizarán cargos reales.")));
        mvc.perform(post(pedidoUrl + "/pagar").session(cliente).param("metodo", "CREDITO_PRUEBA"))
                .andExpect(status().isForbidden());
        mvc.perform(post(pedidoUrl + "/pagar").session(cliente).with(csrf()).param("metodo", "CREDITO_PRUEBA").param("total", "0.01"))
                .andExpect(redirectedUrl(pedidoUrl + "/confirmacion"));
        assertNull(cliente.getAttribute("CARRITO"));
        assertEquals(3, stock(juego));
        assertEquals(1, total("pagos"));
        assertEquals(2, total("licencias_digitales"));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(DISTINCT codigo) FROM licencias_digitales", Integer.class));
        assertEquals(new BigDecimal("51.80"), jdbc.queryForObject("SELECT importe FROM pagos", BigDecimal.class));
        String codigo = jdbc.queryForObject("SELECT codigo FROM licencias_digitales ORDER BY id LIMIT 1", String.class);
        Long licencia = jdbc.queryForObject("SELECT id FROM licencias_digitales ORDER BY id LIMIT 1", Long.class);
        assertTrue(codigo.matches("GH(?:-[A-Z2-9]{4}){4}"));

        mvc.perform(get(pedidoUrl + "/confirmacion").session(cliente)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Tus códigos digitales")));
        mvc.perform(get("/pedidos").session(cliente)).andExpect(status().isOk());
        mvc.perform(get("/biblioteca").session(cliente)).andExpect(status().isOk())
                .andExpect(content().string(containsString("••••-••••-••••-••••")))
                .andExpect(content().string(not(containsString(codigo))));
        mvc.perform(get("/biblioteca/{id}/codigo", licencia).session(cliente)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")).andExpect(content().string(codigo));

        mvc.perform(get(pedidoUrl).session(otro)).andExpect(status().isNotFound());
        mvc.perform(get(pagoUrl).session(otro)).andExpect(status().isNotFound());
        mvc.perform(post(pedidoUrl + "/pagar").session(otro).with(csrf()).param("metodo", "CREDITO_PRUEBA"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/biblioteca").session(otro)).andExpect(status().isOk())
                .andExpect(content().string(containsString("No hay juegos en esta página")));
        mvc.perform(get("/biblioteca/{id}/codigo", licencia).session(otro)).andExpect(status().isNotFound());
        mvc.perform(get("/biblioteca/{id}/codigo", licencia).session(admin)).andExpect(status().isNotFound());
        mvc.perform(get("/biblioteca/{id}/codigo", licencia)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin" + pedidoUrl).session(cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/admin" + pedidoUrl).session(admin)).andExpect(status().isOk())
                .andExpect(content().string(containsString("2 códigos entregados"))).andExpect(content().string(not(containsString(codigo))));

        var otraSesionCliente = login(CLIENTE);
        mvc.perform(get("/biblioteca/{id}/codigo", licencia).session(otraSesionCliente))
                .andExpect(status().isOk()).andExpect(content().string(codigo));
    }

    @Test
    void rechazoReintentableSinStockNiCodigosYConReenvioIdempotente() throws Exception {
        long juego = juego(3);
        var cliente = login(CLIENTE);
        mvc.perform(post("/pedidos/revisar").session(cliente).with(csrf()))
                .andExpect(redirectedUrl("/carrito")).andExpect(flash().attributeExists("errorCompra"));
        mvc.perform(post("/carrito/agregar/{id}", juego).session(cliente).with(csrf())).andExpect(redirectedUrl("/carrito"));
        String pago = mvc.perform(post("/pedidos/revisar").session(cliente).with(csrf())).andReturn().getResponse().getHeader("Location");
        assertNotNull(pago);
        mvc.perform(post("/pedidos/revisar").session(cliente).with(csrf())).andExpect(redirectedUrl(pago));
        String destino = pago.replace("/pago", "/pagar");
        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(post(destino).session(cliente).with(csrf()).param("metodo", "DEBITO_PRUEBA"))
                    .andExpect(redirectedUrl(pago)).andExpect(flash().attribute("pagoRechazado", true));
        }
        assertEquals(3, stock(juego));
        assertEquals(1, total("pedidos"));
        assertEquals(1, total("pagos"));
        assertEquals(0, total("licencias_digitales"));
        assertNotNull(cliente.getAttribute("CARRITO"));

        String confirmacion = pago.replace("/pago", "/confirmacion");
        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(post(destino).session(cliente).with(csrf()).param("metodo", "CREDITO_PRUEBA"))
                    .andExpect(redirectedUrl(confirmacion));
        }
        assertEquals(2, stock(juego));
        assertEquals(1, total("pedidos"));
        assertEquals(2, total("pagos"));
        assertEquals(1, total("licencias_digitales"));
    }

    @Test
    void cambiosDeStockYPrecioExigenRevisarYLosPreciosHistoricosPermanecen() {
        long juego = juego(3);
        long usuario = id(CLIENTE);
        var cantidades = Map.of(juego, 2);
        long primera = pedidos.preparar(usuario, cantidades);
        jdbc.update("UPDATE juegos SET stock = 1 WHERE id = ?", juego);
        assertThrows(ConflictoException.class, () -> pedidos.pagar(primera, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades));
        assertThrows(ConflictoException.class, () -> pedidos.preparar(usuario, cantidades));
        jdbc.update("UPDATE juegos SET stock = 3, precio = 30.00 WHERE id = ?", juego);
        assertThrows(ConflictoException.class, () -> pedidos.pagar(primera, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades));
        long nuevo = pedidos.preparar(usuario, cantidades);
        assertNotEquals(primera, nuevo);
        assertEquals(Pedido.Estado.CANCELADO, pedidos.propio(primera, usuario).estado());
        assertEquals(PedidoService.ResultadoPago.APROBADO, pedidos.pagar(nuevo, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades));
        jdbc.update("UPDATE juegos SET titulo = 'Cambio posterior', precio = 88.00 WHERE id = ?", juego);
        var vista = pedidos.propio(nuevo, usuario);
        assertEquals("Juego QA", vista.detalles().getFirst().titulo());
        assertEquals(new BigDecimal("30.00"), vista.detalles().getFirst().precioUnitario());
        assertEquals(new BigDecimal("60.00"), vista.total());
    }

    @Test
    void dosCompradoresConcurrentesNoPuedenAdquirirLaUltimaUnidad() throws Exception {
        long juego = juego(1);
        long a = id(CLIENTE), b = id(OTRO);
        long pedidoA = pedidos.preparar(a, Map.of(juego, 1)), pedidoB = pedidos.preparar(b, Map.of(juego, 1));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var inicio = new CountDownLatch(1);
            var primero = pool.submit(() -> competir(inicio, pedidoA, a, juego));
            var segundo = pool.submit(() -> competir(inicio, pedidoB, b, juego));
            inicio.countDown();
            assertNotEquals(primero.get(10, TimeUnit.SECONDS), segundo.get(10, TimeUnit.SECONDS));
        }
        assertEquals(0, stock(juego));
        assertEquals(1, total("pagos"));
        assertEquals(1, total("licencias_digitales"));
    }

    @Test
    void doblePagoConcurrenteConfirmaYPersisteUnaSolaVez() throws Exception {
        long juego = juego(2);
        long usuario = id(CLIENTE);
        var cantidades = Map.of(juego, 1);
        long pedido = pedidos.preparar(usuario, cantidades);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var listo = new CountDownLatch(1);
            var a = pool.submit(() -> { listo.await(); return pedidos.pagar(pedido, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades); });
            var b = pool.submit(() -> { listo.await(); return pedidos.pagar(pedido, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades); });
            listo.countDown();
            assertEquals(java.util.Set.of(PedidoService.ResultadoPago.APROBADO, PedidoService.ResultadoPago.YA_CONFIRMADO),
                    java.util.Set.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS)));
        }
        assertEquals(1, stock(juego));
        assertEquals(1, total("pedidos"));
        assertEquals(1, total("pagos"));
        assertEquals(1, total("licencias_digitales"));
    }

    @Test
    void colisionDeCodigoReviertePagoPedidoEInventario() {
        long juego = juego(2);
        long usuario = id(CLIENTE);
        var cantidades = Map.of(juego, 2);
        long pedido = pedidos.preparar(usuario, cantidades);
        doReturn(0).when(aleatorio).nextInt(anyInt());

        assertThrows(DataIntegrityViolationException.class,
                () -> pedidos.pagar(pedido, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades));
        assertEquals(Pedido.Estado.PENDIENTE, pedidos.propio(pedido, usuario).estado());
        assertEquals(2, stock(juego));
        assertEquals(0, total("pagos"));
        assertEquals(0, total("licencias_digitales"));
    }

    @Test
    void reportesExcluyenRechazosYMuestranIndicadoresReales() throws Exception {
        assertEquals(0, reportes.resumen().total().signum());
        assertEquals(0, reportes.resumen().unidades());
        assertTrue(reportes.masVendidos().isEmpty());
        long juego = juego(4);
        long usuario = id(CLIENTE);
        var cantidades = Map.of(juego, 2);
        long pedido = pedidos.preparar(usuario, cantidades);
        assertEquals(1, reportes.resumen().pendientes());
        pedidos.pagar(pedido, usuario, Pago.Metodo.DEBITO_PRUEBA, cantidades);
        assertEquals(0, reportes.resumen().total().signum());
        assertEquals(1, reportes.resumen().pagosRechazados());
        pedidos.pagar(pedido, usuario, Pago.Metodo.CREDITO_PRUEBA, cantidades);

        var ventas = reportes.resumen();
        assertEquals(new BigDecimal("51.80"), ventas.total());
        assertEquals(ventas.total(), ventas.hoy());
        assertEquals(ventas.total(), ventas.mes());
        assertEquals(ventas.total(), ventas.promedio());
        assertEquals(1, ventas.confirmados());
        assertEquals(2, ventas.unidades());
        assertEquals(0, ventas.pendientes());
        assertEquals(1, ventas.pagosRechazados());
        assertEquals(2, reportes.masVendidos().getFirst().unidades());

        var admin = login(ADMIN);
        mvc.perform(get("/admin/dashboard").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Juegos más vendidos")))
                .andExpect(content().string(containsString("Juego QA")));
        mvc.perform(get("/admin/pedidos").session(admin).param("buscar", "compras").param("estado", "CONFIRMADO"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("compras@gamehub.test")));
        mvc.perform(get("/admin/pedidos").session(admin).param("desde", "2026-01-01").param("hasta", "2025-01-01"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("La fecha final debe ser")));
    }

    private boolean competir(CountDownLatch inicio, long pedido, long usuario, long juego) throws InterruptedException {
        assertTrue(inicio.await(4, TimeUnit.SECONDS));
        try {
            return pedidos.pagar(pedido, usuario, Pago.Metodo.CREDITO_PRUEBA, Map.of(juego, 1))
                    == PedidoService.ResultadoPago.APROBADO;
        } catch (ConflictoException e) {
            return false;
        }
    }

    private long juego(int stock) {
        return juegos.saveAndFlush(Juego.builder().titulo("Juego QA").descripcion("Descripción de prueba.")
                .precio(new BigDecimal("25.90")).stock(stock).fechaLanzamiento(LocalDate.of(2025, 6, 15)).build()).getId();
    }

    private long juegoAnterior(String titulo, String descripcion, String precio, int stock, String categoria,
            String... plataformas) {
        long juego = juegos.saveAndFlush(Juego.builder().titulo(titulo).descripcion(descripcion)
                .precio(new BigDecimal(precio)).stock(stock).fechaLanzamiento(LocalDate.of(2025, 6, 15)).build()).getId();
        jdbc.update("INSERT INTO juego_categoria (juego_id, categoria_id) SELECT ?, id FROM categorias WHERE nombre = ?",
                juego, categoria);
        for (String plataforma : plataformas) {
            jdbc.update("INSERT INTO juego_plataforma (juego_id, plataforma_id) SELECT ?, id FROM plataformas WHERE nombre = ?",
                    juego, plataforma);
        }
        return juego;
    }

    private void crear(String email, String rol) {
        usuarios.saveAndFlush(Usuario.builder().email(email).nombre("Cuenta compras QA")
                .password(passwords.encode(PASSWORD)).rol(roles.findByNombre(rol).orElseThrow()).build());
    }

    private long id(String email) {
        return usuarios.findByEmail(email).orElseThrow().getId();
    }

    private int stock(long id) {
        return juegos.findById(id).orElseThrow().getStock();
    }

    private int total(String tabla) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabla, Integer.class);
    }

    private MockHttpSession login(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").with(csrf())
                .with(req -> { req.setRemoteAddr(switch (email) {
                    case CLIENTE -> "192.0.2.31";
                    case ADMIN -> "192.0.2.32";
                    default -> "192.0.2.33";
                }); return req; }).param("email", email).param("password", PASSWORD))
                .andExpect(redirectedUrl("/juegos")).andReturn().getRequest().getSession(false);
    }
}
