package com.proyecto.tienda.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(OutputCaptureExtension.class)
class ClienteResendTest {
    private static final String URL = "https://api.resend.com/emails";
    private static final String CLAVE = "re_clave_ficticia_solo_para_pruebas";
    private static final String FROM = "GAME HUB <cuentas@gamehub.test>";
    private static final String TO = "usuario@gamehub.test";
    private static final String ASUNTO = "Restablece tu contraseña de GAME HUB";
    private static final String HTML = "<p>Enlace con token exclusivamente de prueba</p>";

    private RestClient.Builder builder;
    private MockRestServiceServer servidor;

    @BeforeEach
    void preparar() {
        builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
    }

    @Test
    void enviaJsonConRemitenteConfigurableYDestinatarioRegistrado(CapturedOutput logs) {
        servidor.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + CLAVE))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.from").value(FROM))
                .andExpect(jsonPath("$.to.length()").value(1))
                .andExpect(jsonPath("$.to[0]").value(TO))
                .andExpect(jsonPath("$.subject").value(ASUNTO))
                .andExpect(jsonPath("$.html").value(HTML))
                .andRespond(withSuccess("{\"id\":\"solicitud-aceptada\"}", MediaType.APPLICATION_JSON));

        var cliente = new ClienteResend(builder, CLAVE, FROM);
        assertTrue(cliente.disponible());
        cliente.enviar(TO, ASUNTO, HTML);

        servidor.verify();
        assertFalse(logs.getAll().contains("entregado"));
        sinDatosSensibles(logs);
    }

    @Test
    void sinClaveNoIntentaEnviar() {
        var cliente = new ClienteResend(builder, " ", FROM);
        assertFalse(cliente.disponible());
        cliente.enviar(TO, ASUNTO, HTML);
        servidor.verify();
    }

    @ParameterizedTest
    @CsvSource({
        "401, missing_api_key, Error de autenticación, clave sin autorización",
        "403, invalid_api_key, API key is invalid, clave sin autorización",
        "400, validation_error, API key is invalid, clave sin autorización",
        "403, validation_error, You can only send testing emails to your own email address, destinatario fuera del modo de prueba",
        "403, validation_error, The gamehub.test domain is not verified, dominio sin verificar",
        "422, invalid_from_address, Invalid from address, remitente o solicitud sin autorización",
        "429, rate_limit_exceeded, Rate limit exceeded, límite de envío",
        "503, application_error, Service unavailable, error del servicio"
    })
    void clasificaElRechazoSinRegistrarElCuerpoNiReintentar(int status, String nombre, String mensaje, String esperado,
            CapturedOutput logs) {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatusCode.valueOf(status))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"%s\",\"message\":\"%s %s %s\"}".formatted(nombre, mensaje, CLAVE, HTML)));

        new ClienteResend(builder, CLAVE, FROM).enviar(TO, ASUNTO, HTML);

        servidor.verify();
        assertTrue(logs.getAll().contains(esperado));
        sinDatosSensibles(logs);
    }

    @Test
    void reportaTiempoDeEsperaSinExponerDatos(CapturedOutput logs) {
        servidor.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException(CLAVE)));
        new ClienteResend(builder, CLAVE, FROM).enviar(TO, ASUNTO, HTML);
        servidor.verify();
        assertTrue(logs.getAll().contains("Se agotó el tiempo de espera"));
        sinDatosSensibles(logs);
    }

    @Test
    void reportaErrorDeConexionSinExponerDatos(CapturedOutput logs) {
        servidor.expect(requestTo(URL)).andRespond(withException(new ConnectException(CLAVE)));
        new ClienteResend(builder, CLAVE, FROM).enviar(TO, ASUNTO, HTML);
        servidor.verify();
        assertTrue(logs.getAll().contains("No se pudo conectar"));
        sinDatosSensibles(logs);
    }

    private static void sinDatosSensibles(CapturedOutput logs) {
        assertFalse(logs.getAll().contains(CLAVE));
        assertFalse(logs.getAll().contains(TO));
        assertFalse(logs.getAll().contains(HTML));
    }
}
