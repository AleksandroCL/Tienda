package com.proyecto.tienda.controller.api;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CsrfRestController {
    @GetMapping("/api/csrf")
    public ResponseEntity<Token> token(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Token(csrf.getHeaderName(), csrf.getParameterName(), csrf.getToken()));
    }

    public record Token(String cabecera, String parametro, String token) { }
}
