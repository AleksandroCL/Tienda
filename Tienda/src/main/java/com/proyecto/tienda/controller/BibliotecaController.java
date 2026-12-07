package com.proyecto.tienda.controller;

import com.proyecto.tienda.service.CustomUserDetails;
import com.proyecto.tienda.service.LicenciaDigitalService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/biblioteca")
public class BibliotecaController {
    private final LicenciaDigitalService licencias;

    public BibliotecaController(LicenciaDigitalService licencias) {
        this.licencias = licencias;
    }

    @GetMapping
    public String listar(@AuthenticationPrincipal CustomUserDetails usuario,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", licencias.biblioteca(usuario.getId(), pagina));
        return "biblioteca/lista";
    }

    @GetMapping(value = "/{id}/codigo", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> revelar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails usuario) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.TEXT_PLAIN)
                .body(licencias.codigo(id, usuario.getId()));
    }
}
