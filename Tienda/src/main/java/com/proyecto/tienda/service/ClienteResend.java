package com.proyecto.tienda.service;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class ClienteResend {
    private static final Logger LOG = LoggerFactory.getLogger(ClienteResend.class);
    private static final String API = "https://api.resend.com";

    private final RestClient cliente;
    private final String clave;
    private final String remitente;

    @Autowired
    public ClienteResend(@Value("${app.resend.api-key}") String clave,
            @Value("${app.resend.from}") String remitente) {
        this(RestClient.builder().requestFactory(peticionesConTiempoDeEspera()), clave, remitente);
    }

    ClienteResend(RestClient.Builder builder, String clave, String remitente) {
        this.clave = clave.strip();
        this.remitente = remitente.strip();
        this.cliente = builder.baseUrl(API).build();
    }

    private static SimpleClientHttpRequestFactory peticionesConTiempoDeEspera() {
        var peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofSeconds(3));
        peticiones.setReadTimeout(Duration.ofSeconds(6));
        return peticiones;
    }

    public boolean disponible() {
        return !clave.isBlank() && !remitente.isBlank();
    }

    public void enviar(String destinatario, String asunto, String html) {
        if (!disponible()) return;

        try {
            cliente.post().uri("/emails")
                    .headers(headers -> headers.setBearerAuth(clave))
                    .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                    .body(new Mensaje(remitente, List.of(destinatario), asunto, html))
                    .exchange((request, response) -> {
                        var estado = response.getStatusCode();
                        if (estado.is2xxSuccessful()) {
                            LOG.debug("Resend aceptó la solicitud de correo de recuperación (HTTP {}).", estado.value());
                        } else {
                            ErrorResend error = null;
                            if (estado.value() == 400 || estado.value() == 403 || estado.value() == 422
                                    || estado.value() == 429) {
                                try {
                                    error = response.bodyTo(ErrorResend.class);
                                } catch (RestClientException ignored) {
                                    // Una respuesta sin el JSON esperado se clasifica por estado HTTP.
                                }
                            }
                            LOG.warn("Resend rechazó el correo de recuperación (HTTP {}, {}).",
                                    estado.value(), motivo(estado.value(), error));
                        }
                        return null;
                    });
        } catch (ResourceAccessException e) {
            if (e.getMostSpecificCause() instanceof SocketTimeoutException) {
                LOG.warn("Se agotó el tiempo de espera al solicitar el envío a Resend.");
            } else {
                LOG.warn("No se pudo conectar con Resend para solicitar el envío.");
            }
        } catch (RestClientException | IllegalArgumentException e) {
            LOG.warn("No se pudo completar la solicitud de envío a Resend.");
        }
    }

    private static String motivo(int estado, ErrorResend error) {
        String nombre = error == null || error.name() == null ? "" : error.name();
        String mensaje = error == null || error.message() == null ? "" : error.message().toLowerCase(Locale.ROOT);
        if (estado == 401 || "invalid_api_key".equals(nombre) || "restricted_api_key".equals(nombre)
                || mensaje.contains("api key is invalid")) {
            return "clave sin autorización";
        }
        if (estado == 429) return "límite de envío";
        if (mensaje.contains("testing emails") || mensaje.contains("your own email address")) {
            return "destinatario fuera del modo de prueba";
        }
        if (mensaje.contains("domain") && mensaje.contains("not verified")) {
            return "dominio sin verificar";
        }
        if (estado == 403 || estado == 422 || "invalid_from_address".equals(nombre)) {
            return "remitente o solicitud sin autorización";
        }
        return "error del servicio";
    }

    private record Mensaje(String from, List<String> to, String subject, String html) {
        @Override
        public String toString() {
            return "Mensaje de recuperación";
        }
    }

    private record ErrorResend(String name, String message) {
        @Override
        public String toString() {
            return "Error de Resend";
        }
    }
}
