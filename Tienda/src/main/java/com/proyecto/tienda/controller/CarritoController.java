package com.proyecto.tienda.controller;

import com.proyecto.tienda.service.CarritoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/carrito")
public class CarritoController {
    private static final String REDIRECT_CARRITO = "redirect:/carrito";
    private final CarritoService carrito;

    public CarritoController(CarritoService carrito) {
        this.carrito = carrito;
    }

    @GetMapping
    public String ver(HttpServletRequest request, Model model) {
        var resumen = carrito.resumen(request.getSession(false));
        model.addAttribute("items", resumen.items());
        model.addAttribute("total", resumen.total());
        model.addAttribute("cantidadTotal", resumen.unidades());
        model.addAttribute("cantidadCarrito", resumen.unidades());
        model.addAttribute("cantidadProductos", resumen.items().size());
        model.addAttribute("carritoAjustado", resumen.ajustado());
        return "carrito/carrito";
    }

    @PostMapping("/agregar/{id}")
    public String agregar(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            carrito.agregar(id, session);
        } catch (IllegalStateException e) {
            redirect.addFlashAttribute("errorStock", e.getMessage());
        }
        return REDIRECT_CARRITO;
    }

    @PostMapping("/aumentar/{id}")
    public String aumentar(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            carrito.aumentar(id, session);
        } catch (IllegalStateException e) {
            redirect.addFlashAttribute("errorStock", e.getMessage());
        }
        return REDIRECT_CARRITO;
    }

    @PostMapping("/disminuir/{id}")
    public String disminuir(@PathVariable Long id, HttpSession session) {
        carrito.disminuir(id, session);
        return REDIRECT_CARRITO;
    }

    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Long id, HttpSession session) {
        carrito.eliminar(id, session);
        return REDIRECT_CARRITO;
    }

    @PostMapping("/vaciar")
    public String vaciar(HttpSession session) {
        carrito.vaciar(session);
        return REDIRECT_CARRITO;
    }
}
