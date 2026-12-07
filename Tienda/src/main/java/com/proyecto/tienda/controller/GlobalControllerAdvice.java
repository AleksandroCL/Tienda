package com.proyecto.tienda.controller;

import com.proyecto.tienda.service.CarritoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "com.proyecto.tienda.controller")
public class GlobalControllerAdvice {
    private final CarritoService carrito;

    public GlobalControllerAdvice(CarritoService carrito) {
        this.carrito = carrito;
    }

    @ModelAttribute("cantidadCarrito")
    public int cantidadCarrito(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!"GET".equals(request.getMethod()) || path.equals("/carrito") || path.startsWith("/api/")) return 0;
        return carrito.resumen(request.getSession(false)).unidades();
    }
}
