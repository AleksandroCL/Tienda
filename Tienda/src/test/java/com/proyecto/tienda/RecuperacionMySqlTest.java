package com.proyecto.tienda;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.proyecto.tienda.model.Usuario;
import com.proyecto.tienda.repository.RolRepository;
import com.proyecto.tienda.repository.UsuarioRepository;
import com.proyecto.tienda.service.ClienteResend;
import com.proyecto.tienda.service.RecuperacionService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"spring.profiles.active=test", "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=", "app.bootstrap.demo.enabled=false",
        "app.base-url=https://gamehub.example", "logging.level.root=INFO"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "GAMEHUB_TEST_DB_URL", matches = ".+")
class RecuperacionMySqlTest {
    private static final String EMAIL = "recuperacion@gamehub.test";
    private static final String ORIGINAL = "Original!2026";
    private static final String NUEVA = "ClaveNueva!2026";
    private static final Pattern ENLACE = Pattern.compile("https://gamehub\\.example/auth/restablecer#token=([A-Za-z0-9_-]{43})");

    private static final AtomicInteger ORIGEN = new AtomicInteger(45);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired RolRepository roles;
    @Autowired PasswordEncoder passwords;
    @Autowired RecuperacionService recuperacion;
    @MockitoBean ClienteResend resend;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        GameHubMySqlTest.mysql(properties);
    }

    @BeforeEach
    void preparar() {
        limpiar();
        usuarios.saveAndFlush(Usuario.builder().email(EMAIL).nombre("Cuenta para recuperación")
                .password(passwords.encode(ORIGINAL)).rol(roles.findByNombre("ADMIN").orElseThrow()).build());
        when(resend.disponible()).thenReturn(true);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM tokens_recuperacion");
        usuarios.findByEmail(EMAIL).ifPresent(usuarios::delete);
    }

    @Test
    void cuentaDesconocidaYConocidaRecibenMismaRespuestaYElTokenSoloSeGuardaComoHash() throws Exception {
        mvc.perform(get("/auth/recuperar")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Enviar enlace")));
        mvc.perform(get("/auth/restablecer")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Actualizar contraseña")));
        mvc.perform(post("/auth/recuperar").with(csrf()).with(r -> {r.setRemoteAddr("192.0.2.40"); return r;})
                .param("email", "inexistente@gamehub.test"))
                .andExpect(redirectedUrl("/auth/recuperar")).andExpect(flash().attribute("solicitudRecibida", true));
        verify(resend, never()).enviar(anyString(), anyString(), anyString());

        String token = solicitar();
        String hash = jdbc.queryForObject("SELECT hash_token FROM tokens_recuperacion", String.class);
        assertNotEquals(token, hash);
        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertEquals(15, jdbc.queryForObject("SELECT TIMESTAMPDIFF(MINUTE, emitido_en, vence_en) FROM tokens_recuperacion", Integer.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "USER"})
    void validaContrasenaYCsrfInvalidaSesionYRechazaReutilizacion(String rol) throws Exception {
        Usuario cuenta = usuarios.findByEmail(EMAIL).orElseThrow();
        cuenta.setRol(roles.findByNombre(rol).orElseThrow());
        usuarios.saveAndFlush(cuenta);
        MockHttpSession actual = (MockHttpSession) mvc.perform(post("/login").with(csrf())
                .param("email", EMAIL).param("password", ORIGINAL)).andExpect(redirectedUrl("/juegos"))
                .andReturn().getRequest().getSession(false);
        String token = solicitar();
        mvc.perform(post("/auth/restablecer").param("token", token).param("password", NUEVA).param("confirmarPassword", NUEVA))
                .andExpect(status().isForbidden());
        mvc.perform(post("/auth/restablecer").with(csrf()).param("token", token).param("password", "invalida")
                .param("confirmarPassword", "otra")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Las contraseñas no coinciden.")));
        assertTrue(passwords.matches(ORIGINAL, usuarios.findByEmail(EMAIL).orElseThrow().getPassword()));

        mvc.perform(post("/auth/restablecer").with(csrf()).param("token", token).param("password", NUEVA)
                .param("confirmarPassword", NUEVA)).andExpect(redirectedUrl("/auth/login?restablecida"));
        mvc.perform(get("/biblioteca").session(actual)).andExpect(status().is3xxRedirection());
        assertTrue(actual.isInvalid());
        assertTrue(passwords.matches(NUEVA, usuarios.findByEmail(EMAIL).orElseThrow().getPassword()));
        assertFalse(recuperacion.restablecer(token, "OtraClave!2026"));
        mvc.perform(post("/login").with(csrf()).param("email", EMAIL).param("password", NUEVA))
                .andExpect(redirectedUrl("/juegos"));
    }

    @Test
    void tokenVencidoNoCambiaLaClaveYUnoNuevoInvalidaElAnterior() throws Exception {
        String previo = solicitar();
        jdbc.update("""
                UPDATE tokens_recuperacion
                SET emitido_en = emitido_en - INTERVAL 16 MINUTE,
                    vence_en = vence_en - INTERVAL 16 MINUTE
                """);
        assertFalse(recuperacion.restablecer(previo, NUEVA));

        clearInvocations(resend);
        String nuevo = solicitar();
        assertNotEquals(previo, nuevo);
        assertFalse(recuperacion.restablecer(previo, NUEVA));
        assertTrue(recuperacion.restablecer(nuevo, NUEVA));
    }

    @Test
    void soloUnaPeticionConcurrenteConsumeElToken() throws Exception {
        String token = solicitar();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var listo = new CountDownLatch(1);
            var primera = pool.submit(() -> { listo.await(); return recuperacion.restablecer(token, NUEVA); });
            var segunda = pool.submit(() -> { listo.await(); return recuperacion.restablecer(token, "OtraClave!2026"); });
            listo.countDown();
            assertNotEquals(primera.get(6, TimeUnit.SECONDS), segunda.get(6, TimeUnit.SECONDS));
        }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM tokens_recuperacion", Integer.class));
    }

    @Test
    void errorDelProveedorConservaRespuestaGenericaYNoCambiaLaCuenta() throws Exception {
        doThrow(new IllegalStateException("dato sensible del proveedor")).when(resend)
                .enviar(anyString(), anyString(), anyString());
        mvc.perform(post("/auth/recuperar").with(csrf()).with(r -> {r.setRemoteAddr("192.0.2.44"); return r;})
                .param("email", EMAIL)).andExpect(redirectedUrl("/auth/recuperar"))
                .andExpect(flash().attribute("solicitudRecibida", true));
        verify(resend, timeout(4000)).enviar(eq(EMAIL), anyString(), anyString());
        assertTrue(passwords.matches(ORIGINAL, usuarios.findByEmail(EMAIL).orElseThrow().getPassword()));
    }

    @Test
    void sinClaveDeEnvioElFormularioMuestraDisponibilidadYNoGeneraTokens() throws Exception {
        when(resend.disponible()).thenReturn(false);
        mvc.perform(get("/auth/recuperar")).andExpect(status().isOk())
                .andExpect(content().string(containsString("La recuperación por correo no está disponible")))
                .andExpect(content().string(not(containsString("Enviar enlace"))));
        mvc.perform(post("/auth/recuperar").with(csrf()).param("email", EMAIL))
                .andExpect(redirectedUrl("/auth/recuperar"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM tokens_recuperacion", Integer.class));
        verify(resend, never()).enviar(anyString(), anyString(), anyString());
    }

    private String solicitar() throws Exception {
        var respuesta = mvc.perform(post("/auth/recuperar").with(csrf())
                .with(r -> {r.setRemoteAddr("192.0.2." + ORIGEN.incrementAndGet()); return r;})
                .param("email", EMAIL)).andExpect(redirectedUrl("/auth/recuperar"))
                .andExpect(flash().attribute("solicitudRecibida", true)).andReturn();
        var html = ArgumentCaptor.forClass(String.class);
        verify(resend, timeout(4000)).enviar(eq(EMAIL), eq("Restablece tu contraseña de GAME HUB"), html.capture());
        assertTrue(html.getValue().contains("<html"));
        assertTrue(html.getValue().contains("15 minutos"));
        var enlace = ENLACE.matcher(html.getValue());
        assertTrue(enlace.find());
        var token = enlace.group(1);
        assertFalse(respuesta.getResponse().getContentAsString().contains(token));
        mvc.perform(get("/auth/recuperar").flashAttrs(respuesta.getFlashMap()))
                .andExpect(content().string(containsString("correo no deseado")))
                .andExpect(content().string(not(containsString(token))));
        return token;
    }
}
