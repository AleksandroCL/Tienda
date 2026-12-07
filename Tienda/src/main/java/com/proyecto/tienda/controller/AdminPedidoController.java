package com.proyecto.tienda.controller;

import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.service.PedidoService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/admin/pedidos")
public class AdminPedidoController {
    private final PedidoService pedidos;

    public AdminPedidoController(PedidoService pedidos) {
        this.pedidos = pedidos;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String buscar,
            @RequestParam(required = false) Pedido.Estado estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("buscar", buscar);
        model.addAttribute("estado", estado);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("estados", Pedido.Estado.values());
        try {
            model.addAttribute("pagina", pedidos.buscarAdmin(buscar, estado, desde, hasta, pagina));
        } catch (ConflictoException e) {
            model.addAttribute("errorFiltro", e.getMessage());
        }
        return "admin/pedidos/lista";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("pedido", pedidos.detalleAdmin(id));
        model.addAttribute("confirmacion", false);
        model.addAttribute("administracion", true);
        return "pedidos/detalle";
    }
}
