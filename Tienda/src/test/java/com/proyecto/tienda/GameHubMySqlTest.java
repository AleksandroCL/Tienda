package com.proyecto.tienda;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.proyecto.tienda.model.Usuario;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.repository.RolRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import java.net.URI;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import java.sql.SQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = {"spring.profiles.active=test", "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:db/schema.sql", "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=", "app.bootstrap.demo.enabled=false"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "GAMEHUB_TEST_DB_URL", matches = ".+")
class GameHubMySqlTest {
    private static final String PASSWORD = "Prueba!2026";
    private static final String ADMIN = "admin@gamehub.test";
    private static final String SEGUNDO_ADMIN = "segundo@gamehub.test";
    private static final String USER = "usuario@gamehub.test";

    private static final AtomicInteger ORIGEN_LOGIN = new AtomicInteger(60);

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired RolRepository roles;
    @Autowired JuegoRepository juegos;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        String url = System.getenv("GAMEHUB_TEST_DB_URL");
        if (!url.startsWith("jdbc:mysql://") || !"/gamehub_test".equals(URI.create(url.substring(5)).getPath())) {
            throw new IllegalArgumentException("Las pruebas requieren una base MySQL aislada llamada gamehub_test.");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("GAMEHUB_TEST_DB_USERNAME"));
        properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("GAMEHUB_TEST_DB_PASSWORD", ""));
    }

    @BeforeEach
    void datos() {
        juegos.deleteAll();
        jdbc.update("DELETE FROM categorias WHERE nombre LIKE 'QA-%'");
        jdbc.update("DELETE FROM plataformas WHERE nombre LIKE 'QA-%'");
        jdbc.update("DELETE FROM consultas_soporte WHERE email LIKE '%@gamehub.test'");
        usuarios.deleteAll();
        crearCuenta(ADMIN, "ADMIN");
        crearCuenta(USER, "USER");
    }

    @Test
    void registroValidaConfirmacionYCorreoUnicoYGuardaBCrypt() throws Exception {
        mvc.perform(post("/auth/registro").with(csrf()).param("nombre", "Nombre")
                .param("email", "incorrecto").param("password", PASSWORD).param("confirmarPassword", "otra"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Las contraseñas no coinciden.")));

        mvc.perform(post("/auth/registro").with(csrf()).param("nombre", "Nombre")
                .param("email", "NUEVO@gamehub.test").param("password", PASSWORD).param("confirmarPassword", PASSWORD))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/auth/login?exito"));
        var cuenta = usuarios.findByEmail("nuevo@gamehub.test").orElseThrow();
        assertEquals("USER", cuenta.getRol().getNombre());
        assertNotEquals(PASSWORD, cuenta.getPassword());
        assertTrue(passwords.matches(PASSWORD, cuenta.getPassword()));

        mvc.perform(post("/auth/registro").with(csrf()).param("nombre", "Otro").param("email", "nuevo@gamehub.test")
                .param("password", PASSWORD).param("confirmarPassword", PASSWORD))
                .andExpect(status().isOk()).andExpect(content().string(containsString("ya está registrado")));
    }

    @Test
    void loginRecuperaNavegacionYRechazaDestinoExterno() throws Exception {
        var pendiente = session(mvc.perform(get("/carrito"))
                .andExpect(status().is3xxRedirection()).andReturn());
        mvc.perform(post("/login").session(pendiente).with(csrf()).param("email", USER).param("password", PASSWORD)
                .param("volver", "https://example.invalid/"))
                .andExpect(status().is3xxRedirection()).andExpect(header().string("Location", containsString("/carrito")));

        mvc.perform(post("/login").with(csrf()).param("email", USER).param("password", "incorrecta"))
                .andExpect(redirectedUrl("/auth/login?error"));
        mvc.perform(post("/login").with(csrf()).param("email", USER).param("password", PASSWORD).param("volver", "/juegos/42"))
                .andExpect(redirectedUrl("/juegos/42"));
    }

    @Test
    void rolesCsrfLogoutYRespuestaJson() throws Exception {
        var admin = login(ADMIN);
        var usuario = login(USER);
        mvc.perform(get("/admin/dashboard").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/admin/dashboard").session(usuario)).andExpect(status().isForbidden());
        mvc.perform(get("/api/csrf")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/csrf").session(admin)).andExpect(jsonPath("$.cabecera").value("X-CSRF-TOKEN"));
        mvc.perform(post("/api/categorias").session(admin).contentType("application/json").content("{\"nombre\":\"QA-CSRF\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(post("/api/categorias").session(usuario).with(csrf()).contentType("application/json").content("{\"nombre\":\"QA-USER\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(admin).with(csrf())).andExpect(redirectedUrl("/auth/login?logout"));
        assertTrue(admin.isInvalid());
    }

    @Test
    void crudRestMantieneLasAsociacionesEImpideBorrarUnaReferenciaActiva() throws Exception {
        var admin = login(ADMIN);
        long categoria = crearReferencia(admin, "/api/categorias", "QA-Aventura");
        long plataforma = crearReferencia(admin, "/api/plataformas", "QA-PC");
        long otra = crearReferencia(admin, "/api/plataformas", "QA-Consola");
        mvc.perform(get("/api/categorias/{id}", categoria)).andExpect(jsonPath("$.nombre").value("QA-Aventura"));
        mvc.perform(get("/api/plataformas")).andExpect(status().isOk());
        mvc.perform(post("/api/plataformas").session(admin).with(csrf()).contentType("application/json")
                .content("{\"nombre\":\"qa-pc\"}")).andExpect(status().isConflict());
        mvc.perform(put("/api/categorias/{id}", categoria).session(admin).with(csrf()).contentType("application/json")
                .content("{\"nombre\":\"QA-Acción\"}")).andExpect(jsonPath("$.nombre").value("QA-Acción"));
        mvc.perform(put("/api/plataformas/{id}", otra).session(admin).with(csrf()).contentType("application/json")
                .content("{\"nombre\":\"QA-Consola B\"}")).andExpect(jsonPath("$.nombre").value("QA-Consola B"));

        String payload = juegoJson("QA-Juego", 3, categoria, plataforma, otra);
        var creado = mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json").content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.plataformas.length()").value(2)).andReturn();
        String ruta = creado.getResponse().getHeader("Location");
        long id = id(ruta);
        mvc.perform(get(ruta)).andExpect(jsonPath("$.categorias[0].id").value(categoria)).andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/api/juegos").param("buscar", "QA-Jue").param("plataformaId", Long.toString(otra)))
                .andExpect(jsonPath("$.totalResultados").value(1));
        mvc.perform(put(ruta).session(admin).with(csrf()).contentType("application/json")
                .content(juegoJson("QA-Editado", 2, categoria, plataforma, otra)))
                .andExpect(jsonPath("$.titulo").value("QA-Editado")).andExpect(jsonPath("$.plataformas.length()").value(2));
        var stockInvalido = assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE juegos SET stock = -1 WHERE id = ?", id));
        assertEquals(3819, assertInstanceOf(SQLException.class, stockInvalido.getMostSpecificCause()).getErrorCode());
        mvc.perform(delete("/api/categorias/{id}", categoria).session(admin).with(csrf())).andExpect(status().isConflict());
        mvc.perform(delete("/api/plataformas/{id}", plataforma).session(admin).with(csrf())).andExpect(status().isConflict());
        mvc.perform(delete(ruta).session(admin).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(ruta)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(delete("/api/categorias/{id}", categoria).session(admin).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/plataformas/{id}", plataforma).session(admin).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void mvcEditaUnJuegoConVariasPlataformas() throws Exception {
        var admin = login(ADMIN);
        long categoria = crearReferencia(admin, "/api/categorias", "QA-Categoría");
        long pc = crearReferencia(admin, "/api/plataformas", "QA-PC");
        long consola = crearReferencia(admin, "/api/plataformas", "QA-Consola");
        mvc.perform(post("/juegos/nuevo").session(admin).with(csrf()).param("titulo", "QA-MVC")
                .param("descripcion", "Descripción de prueba").param("precio", "12.90").param("stock", "5")
                .param("fechaLanzamiento", "2025-08-01").param("categoriaIds", String.valueOf(categoria))
                .param("plataformaIds", String.valueOf(pc), String.valueOf(consola)))
                .andExpect(redirectedUrl("/juegos"));
        long id = juegos.findAll().getFirst().getId();
        mvc.perform(get("/juegos/editar/{id}", id).session(admin))
                .andExpect(status().isOk()).andExpect(content().string(containsString("multiple")));
        mvc.perform(post("/juegos/editar/{id}", id).session(admin).with(csrf()).param("titulo", "QA-MVC editado")
                .param("descripcion", "Otra descripción").param("precio", "14.25").param("stock", "6")
                .param("fechaLanzamiento", "2025-08-01").param("categoriaIds", String.valueOf(categoria))
                .param("plataformaIds", String.valueOf(pc), String.valueOf(consola)))
                .andExpect(redirectedUrl("/juegos"));
        assertEquals(2, juegos.buscarDetalle(id).orElseThrow().getPlataformas().size());
        mvc.perform(post("/juegos/eliminar/{id}", id).session(admin).with(csrf())).andExpect(redirectedUrl("/juegos"));
        assertFalse(juegos.existsById(id));
    }

    @Test
    void erroresRestYMvcPresentanDatosInvalidos() throws Exception {
        var admin = login(ADMIN);
        mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json").content("{malformado"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json").content(juegoJson("QA-Inválido", -1, 1, 1, 2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.stock").exists());
        mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json").content(juegoJson("QA-Inexistente", 1, 99999, 99999, 88888)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.categoriaIds").exists());
        String urlInvalida = juegoJson("QA-URL", 1, 1, 1, 2).replaceFirst("\\{", "{\"imagenUrl\":\"archivo-local.png\",");
        mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json").content(urlInvalida))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.imagenUrl").exists());
        mvc.perform(get("/juegos/texto")).andExpect(status().isBadRequest());
        mvc.perform(get("/juegos/999999")).andExpect(status().isNotFound());
        mvc.perform(post("/admin/plataformas/nueva").session(admin).with(csrf()).param("nombre", " "))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Escribe el nombre de la plataforma.")));
    }

    @Test
    void carritoRespetaStockYDepuraUnaReferenciaEliminada() throws Exception {
        var admin = login(ADMIN);
        var usuario = login(USER);
        long categoria = crearReferencia(admin, "/api/categorias", "QA-Carrito");
        long pc = crearReferencia(admin, "/api/plataformas", "QA-Carrito");
        var juego = mvc.perform(post("/api/juegos").session(admin).with(csrf()).contentType("application/json")
                .content(juegoJson("QA-Carrito", 1, categoria, pc, pc))).andExpect(status().isCreated()).andReturn();
        long id = id(juego.getResponse().getHeader("Location"));
        var detalle = mvc.perform(get("/juegos/{id}", id)).andExpect(status().isOk()).andReturn();
        assertNull(detalle.getRequest().getSession(false));
        assertTrue(detalle.getResponse().getContentAsString().contains("/auth/login"));
        assertFalse(detalle.getResponse().getContentAsString().contains("placeholder-juego.png"));
        mvc.perform(post("/carrito/agregar/{id}", id).session(usuario).with(csrf())).andExpect(redirectedUrl("/carrito"));
        mvc.perform(post("/carrito/aumentar/{id}", id).session(usuario).with(csrf()))
                .andExpect(flash().attributeExists("errorStock"));
        mvc.perform(get("/carrito").session(usuario)).andExpect(model().attribute("cantidadTotal", 1));
        mvc.perform(delete("/api/juegos/{id}", id).session(admin).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/carrito").session(usuario)).andExpect(model().attribute("cantidadTotal", 0))
                .andExpect(model().attribute("carritoAjustado", true));
        assertNull(usuario.getAttribute("CARRITO"));
    }

    @Test
    void cambioDeRolYEliminacionRevocanUnaSesionYaAbierta() throws Exception {
        var admin = login(ADMIN);
        var usuario = login(USER);
        var cuenta = usuarios.findByEmail(USER).orElseThrow();
        mvc.perform(post("/admin/usuarios/editar/{id}", cuenta.getId()).session(admin).with(csrf())
                .param("nombre", cuenta.getNombre()).param("email", USER)
                .param("rolId", roles.findByNombre("ADMIN").orElseThrow().getId().toString()))
                .andExpect(redirectedUrl("/admin/usuarios"));
        mvc.perform(get("/admin/dashboard").session(usuario)).andExpect(status().is3xxRedirection());
        assertTrue(usuario.isInvalid());
        var usuarioAscendido = login(USER);
        mvc.perform(get("/admin/dashboard").session(usuarioAscendido)).andExpect(status().isOk());
        mvc.perform(post("/admin/usuarios/eliminar/{id}", cuenta.getId()).session(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"));
        mvc.perform(get("/admin/dashboard").session(usuarioAscendido)).andExpect(status().is3xxRedirection());
        assertTrue(usuarioAscendido.isInvalid());
    }

    @Test
    void dosAdministradoresConcurrentesNoPuedenDegradarseMutuamente() throws Exception {
        var segundo = crearCuenta(SEGUNDO_ADMIN, "ADMIN");
        var primero = usuarios.findByEmail(ADMIN).orElseThrow();
        var sesionPrimero = login(ADMIN);
        var sesionSegundo = login(SEGUNDO_ADMIN);
        var inicio = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> degradar(inicio, sesionPrimero, segundo));
            var b = pool.submit(() -> degradar(inicio, sesionSegundo, primero));
            inicio.countDown();
            assertTrue(a.get(10, TimeUnit.SECONDS) < 500);
            assertTrue(b.get(10, TimeUnit.SECONDS) < 500);
        }
        assertEquals(1, usuarios.countByRolNombre("ADMIN"));
    }

    @Test
    void ultimoAdministradorNoPuedeDegradarseNiEliminarse() throws Exception {
        var admin = login(ADMIN);
        var cuenta = usuarios.findByEmail(ADMIN).orElseThrow();
        mvc.perform(post("/admin/usuarios/editar/{id}", cuenta.getId()).session(admin).with(csrf())
                .param("nombre", cuenta.getNombre()).param("email", ADMIN)
                .param("rolId", roles.findByNombre("USER").orElseThrow().getId().toString()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("No puedes quitarte tu propio rol")));
        mvc.perform(post("/admin/usuarios/eliminar/{id}", cuenta.getId()).session(admin).with(csrf()))
                .andExpect(flash().attributeExists("error"));
        assertEquals(1, usuarios.countByRolNombre("ADMIN"));
    }

    @Test
    void soporteValidaPersisteYRestringeLaBandeja() throws Exception {
        mvc.perform(post("/soporte/consulta").with(csrf()).param("nombre", "Cliente").param("email", "cliente@gamehub.test")
                .param("asunto", "Evaluación").param("mensaje", "Deseo consultar por disponibilidad."))
                .andExpect(redirectedUrl("/soporte/ayuda#contacto")).andExpect(flash().attributeExists("consultaRegistrada"));
        mvc.perform(get("/admin/soporte").session(login(USER))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/soporte").session(login(ADMIN))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Deseo consultar por disponibilidad.")));
    }

    @Test
    void limitaEnviosPublicosReiterados() throws Exception {
        RequestPostProcessor origen = request -> { request.setRemoteAddr("192.0.2.25"); return request; };
        for (int intento = 0; intento < 8; intento++) {
            mvc.perform(post("/auth/registro").with(origen).with(csrf())).andExpect(status().isOk());
        }
        mvc.perform(post("/auth/registro").with(origen).with(csrf())).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    private int degradar(CountDownLatch inicio, MockHttpSession session, Usuario objetivo) throws Exception {
        assertTrue(inicio.await(5, TimeUnit.SECONDS));
        return mvc.perform(post("/admin/usuarios/editar/{id}", objetivo.getId()).session(session).with(csrf())
                .param("nombre", objetivo.getNombre()).param("email", objetivo.getEmail())
                .param("rolId", roles.findByNombre("USER").orElseThrow().getId().toString()))
                .andReturn().getResponse().getStatus();
    }

    private Usuario crearCuenta(String email, String rol) {
        return usuarios.saveAndFlush(Usuario.builder().nombre("Cuenta QA").email(email).password(passwords.encode(PASSWORD))
                .rol(roles.findByNombre(rol).orElseThrow()).build());
    }

    private MockHttpSession login(String email) throws Exception {
        var resultado = mvc.perform(post("/login").with(csrf()).with(request -> {
                    request.setRemoteAddr("192.0.2." + ORIGEN_LOGIN.incrementAndGet());
                    return request;
                }).param("email", email).param("password", PASSWORD))
                .andExpect(redirectedUrl("/juegos")).andReturn();
        return session(resultado);
    }

    private MockHttpSession session(MvcResult resultado) {
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private long crearReferencia(MockHttpSession admin, String ruta, String nombre) throws Exception {
        var resultado = mvc.perform(post(ruta).session(admin).with(csrf()).contentType("application/json")
                .content("{\"nombre\":\"" + nombre + "\"}")).andExpect(status().isCreated()).andReturn();
        return id(resultado.getResponse().getHeader("Location"));
    }

    private long id(String ruta) {
        assertNotNull(ruta);
        return Long.parseLong(ruta.substring(ruta.lastIndexOf('/') + 1));
    }

    private String juegoJson(String titulo, int stock, long categoria, long plataforma, long otra) {
        return """
                {"titulo":"%s","descripcion":"Descripción de prueba","precio":25.90,"stock":%d,
                  "fechaLanzamiento":"2025-08-01","categoriaIds":[%d],"plataformaIds":[%d,%d]}
                """.formatted(titulo, stock, categoria, plataforma, otra);
    }
}
