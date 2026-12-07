package com.proyecto.tienda.controller;

import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.service.CarritoService;
import com.proyecto.tienda.service.CustomUserDetails;
import com.proyecto.tienda.service.PedidoService;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;

@Controller
@RequestMapping("/pedidos")
public class PedidoController {
    private final PedidoService pedidos;
    private final CarritoService carrito;

    public PedidoController(PedidoService pedidos, CarritoService carrito) {
        this.pedidos = pedidos;
        this.carrito = carrito;
    }

    @GetMapping
    public String listar(@AuthenticationPrincipal CustomUserDetails usuario,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", pedidos.propios(usuario.getId(), pagina));
        return "pedidos/lista";
    }

    @PostMapping("/revisar")
    public String preparar(@AuthenticationPrincipal CustomUserDetails usuario, HttpSession session, RedirectAttributes mensajes) {
        synchronized (WebUtils.getSessionMutex(session)) {
            try {
                Long id = pedidos.preparar(usuario.getId(), carrito.cantidades(session));
                return "redirect:/pedidos/" + id + "/pago";
            } catch (ConflictoException e) {
                mensajes.addFlashAttribute("errorCompra", e.getMessage());
                return "redirect:/carrito";
            }
        }
    }

    @GetMapping("/{id}/pago")
    public String pago(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails usuario, Model model) {
        var pedido = pedidos.propio(id, usuario.getId());
        if (pedido.estado() == Pedido.Estado.CONFIRMADO) return "redirect:/pedidos/" + id + "/confirmacion";
        if (pedido.estado() == Pedido.Estado.CANCELADO) return "redirect:/pedidos/" + id;
        model.addAttribute("pedido", pedido);
        return "pedidos/pago";
    }

    @PostMapping("/{id}/pagar")
    public String pagar(@PathVariable Long id, @RequestParam Pago.Metodo metodo,
            @AuthenticationPrincipal CustomUserDetails usuario, HttpSession session, RedirectAttributes mensajes) {
        synchronized (WebUtils.getSessionMutex(session)) {
            try {
                var resultado = pedidos.pagar(id, usuario.getId(), metodo, carrito.cantidades(session));
                if (resultado == PedidoService.ResultadoPago.RECHAZADO) {
                    mensajes.addFlashAttribute("pagoRechazado", true);
                    return "redirect:/pedidos/" + id + "/pago";
                }
                if (resultado == PedidoService.ResultadoPago.APROBADO) carrito.vaciar(session);
                return "redirect:/pedidos/" + id + "/confirmacion";
            } catch (ConflictoException e) {
                mensajes.addFlashAttribute("errorCompra", e.getMessage());
                return "redirect:/carrito";
            }
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails usuario, Model model) {
        model.addAttribute("pedido", pedidos.propio(id, usuario.getId()));
        model.addAttribute("confirmacion", false);
        model.addAttribute("administracion", false);
        return "pedidos/detalle";
    }

    @GetMapping("/{id}/confirmacion")
    public String confirmacion(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails usuario, Model model) {
        var pedido = pedidos.propio(id, usuario.getId());
        if (pedido.estado() != Pedido.Estado.CONFIRMADO) return "redirect:/pedidos/" + id;
        model.addAttribute("pedido", pedido);
        model.addAttribute("confirmacion", true);
        model.addAttribute("administracion", false);
        return "pedidos/detalle";
    }
}
