package com.proyecto.tienda.service;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

@Service
public class CorreoRecuperacionService {
    private static final Logger LOG = LoggerFactory.getLogger(CorreoRecuperacionService.class);
    private final ClienteResend correo;
    private final SpringTemplateEngine plantillas;
    private final String baseUrl;

    public CorreoRecuperacionService(ClienteResend correo, SpringTemplateEngine plantillas,
            @Value("${app.base-url:}") String baseUrl) {
        this.correo = correo;
        this.plantillas = plantillas;
        this.baseUrl = urlConfiable(baseUrl);
    }

    public boolean disponible() {
        return baseUrl != null && correo.disponible();
    }

    @Async
    @TransactionalEventListener
    public void enviar(RecuperacionSolicitada evento) {
        try {
            var contexto = new Context(Locale.forLanguageTag("es"));
            contexto.setVariable("enlace", baseUrl + "/auth/restablecer#token=" + evento.token());
            String html = plantillas.process("auth/correo-recuperacion", contexto);
            correo.enviar(evento.email(), "Restablece tu contraseña de GAME HUB", html);
        } catch (RuntimeException e) {
            LOG.warn("No se pudo preparar el correo de recuperación.");
        }
    }

    private static String urlConfiable(String valor) {
        if (valor.isBlank()) return null;
        try {
            var uri = URI.create(valor.strip());
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                return null;
            }
            var esquema = uri.getScheme();
            boolean local = Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost().toLowerCase(Locale.ROOT));
            if (!"https".equalsIgnoreCase(esquema) && !(local && "http".equalsIgnoreCase(esquema))) return null;
            return uri.normalize().toASCIIString().replaceAll("/+$", "");
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public record RecuperacionSolicitada(String email, String token) {
        @Override
        public String toString() {
            return "RecuperacionSolicitada";
        }
    }
}
