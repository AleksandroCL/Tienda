package com.proyecto.tienda.controller;

import com.proyecto.tienda.dto.RestablecerPasswordDTO;
import com.proyecto.tienda.dto.SolicitudRecuperacionDTO;
import com.proyecto.tienda.service.RecuperacionService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auth")
public class RecuperacionController {
    private final RecuperacionService recuperacion;

    public RecuperacionController(RecuperacionService recuperacion) {
        this.recuperacion = recuperacion;
    }

    @ModelAttribute("recuperacionDisponible")
    public boolean disponible() {
        return recuperacion.disponible();
    }

    @GetMapping("/recuperar")
    public String mostrarSolicitud(Model model) {
        model.addAttribute("solicitud", new SolicitudRecuperacionDTO());
        return "auth/recuperar";
    }

    @PostMapping("/recuperar")
    public String solicitar(@Valid @ModelAttribute("solicitud") SolicitudRecuperacionDTO dto, BindingResult resultado,
            RedirectAttributes mensajes) {
        if (resultado.hasErrors()) return "auth/recuperar";
        if (recuperacion.disponible()) {
            recuperacion.solicitar(dto.getEmail());
            mensajes.addFlashAttribute("solicitudRecibida", true);
        }
        return "redirect:/auth/recuperar";
    }

    @GetMapping("/restablecer")
    public String mostrarCambio(Model model, HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        model.addAttribute("cambio", new RestablecerPasswordDTO());
        return "auth/restablecer";
    }

    @PostMapping("/restablecer")
    public String restablecer(@Valid @ModelAttribute("cambio") RestablecerPasswordDTO dto, BindingResult resultado,
            HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        if (!resultado.hasFieldErrors("confirmarPassword") && !Objects.equals(dto.getPassword(), dto.getConfirmarPassword())) {
            resultado.rejectValue("confirmarPassword", "coincidencia", "Las contraseñas no coinciden.");
        }
        if (!resultado.hasErrors()) {
            if (recuperacion.restablecer(dto.getToken(), dto.getPassword())) return "redirect:/auth/login?restablecida";
            resultado.rejectValue("token", "vencido", "El enlace venció o ya fue utilizado. Solicita uno nuevo.");
        }
        dto.setPassword(null);
        dto.setConfirmarPassword(null);
        if (resultado.hasFieldErrors("token")) dto.setToken(null);
        return "auth/restablecer";
    }
}
