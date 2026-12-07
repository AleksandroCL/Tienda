package com.proyecto.tienda.service;

import com.proyecto.tienda.dto.JuegoVendido;
import com.proyecto.tienda.dto.ResumenVentas;
import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.repository.DetallePedidoRepository;
import com.proyecto.tienda.repository.PagoRepository;
import com.proyecto.tienda.repository.PedidoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReporteVentasService {
    private final PedidoRepository pedidos;
    private final PagoRepository pagos;
    private final DetallePedidoRepository detalles;
    private final Clock reloj;

    public ReporteVentasService(PedidoRepository pedidos, PagoRepository pagos, DetallePedidoRepository detalles, Clock reloj) {
        this.pedidos = pedidos;
        this.pagos = pagos;
        this.detalles = detalles;
        this.reloj = reloj;
    }

    public ResumenVentas resumen() {
        var hoy = LocalDate.now(reloj);
        var importes = pedidos.ventas(Pedido.Estado.CONFIRMADO, Pago.Estado.APROBADO,
                hoy.atStartOfDay(), hoy.withDayOfMonth(1).atStartOfDay());
        var promedio = importes.getCantidad() == 0 ? BigDecimal.ZERO
                : importes.getTotal().divide(BigDecimal.valueOf(importes.getCantidad()), 2, RoundingMode.HALF_UP);
        return new ResumenVentas(importes.getTotal(), importes.getHoy(), importes.getMes(), importes.getCantidad(),
                pedidos.countByEstado(Pedido.Estado.PENDIENTE), pagos.countByEstado(Pago.Estado.RECHAZADO),
                detalles.unidadesVendidas(), promedio);
    }

    public List<JuegoVendido> masVendidos() {
        return detalles.masVendidos(PageRequest.of(0, 5));
    }

    public List<UltimoPedido> ultimos() {
        return pedidos.findTop5ByOrderByIdDesc().stream()
                .map(p -> new UltimoPedido(p.getId(), p.getNumero(), p.getUsuario().getNombre(), p.getTotal(), p.getEstado())).toList();
    }

    public record UltimoPedido(Long id, String numero, String cliente, BigDecimal total, Pedido.Estado estado) { }
}
