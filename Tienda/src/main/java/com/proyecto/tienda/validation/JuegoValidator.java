package com.proyecto.tienda.validation;

import com.proyecto.tienda.dto.JuegoFormDTO;
import java.net.URI;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

@Component
public class JuegoValidator implements Validator {
    @Override
    public boolean supports(Class<?> type) {
        return JuegoFormDTO.class.isAssignableFrom(type);
    }

    @Override
    public void validate(Object target, Errors errors) {
        JuegoFormDTO juego = (JuegoFormDTO) target;
        String url = juego.getImagenUrl();
        if (url != null && !url.isBlank() && !esUrlDeImagen(url.strip())) {
            errors.rejectValue("imagenUrl", "url.invalida",
                    "Escribe una URL HTTP o HTTPS válida o una ruta de portada en /img/juegos/.");
        }
    }

    private boolean esUrlDeImagen(String url) {
        if (url.matches("/img/juegos/[a-z0-9-]+\\.jpg")) {
            return true;
        }
        try {
            URI uri = URI.create(url);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
