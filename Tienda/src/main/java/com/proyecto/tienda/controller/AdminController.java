package com.proyecto.tienda.controller;

import com.proyecto.tienda.service.DashboardService;
import com.proyecto.tienda.service.ReporteVentasService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final DashboardService dashboard;

    private final ReporteVentasService ventas;

    public AdminController(DashboardService dashboard, ReporteVentasService ventas) {
        this.dashboard = dashboard;
        this.ventas = ventas;
    }

    @GetMapping("/dashboard")
    public String mostrarDashboard(Model model) {
        model.addAttribute("resumen", dashboard.obtenerResumen());
        model.addAttribute("ventas", ventas.resumen());
        model.addAttribute("masVendidos", ventas.masVendidos());
        model.addAttribute("ultimosPedidos", ventas.ultimos());
        return "admin/dashboard";
    }
}
