package com.proyecto.tienda.controller;

import com.proyecto.tienda.service.JuegoService;
import com.proyecto.tienda.service.PlataformaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
    private final JuegoService juegos;
    private final PlataformaService plataformas;

    public HomeController(JuegoService juegos, PlataformaService plataformas) {
        this.juegos = juegos;
        this.plataformas = plataformas;
    }

    @GetMapping("/")
    public String inicio(Model model) {
        model.addAttribute("ultimosJuegos", juegos.novedades());
        model.addAttribute("plataformas", plataformas.listar());
        return "Home/home";
    }
}
