package com.proyecto.tienda.dto;

import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoVista(Long id, String numero, LocalDateTime creadoEn, LocalDateTime confirmadoEn,
        BigDecimal total, Pedido.Estado estado, String cliente, String correo, List<Linea> detalles,
        List<PagoVista> pagos, long licenciasEntregadas) {

    public record Linea(String titulo, String plataformas, String imagenUrl, int cantidad, int stockCotizado,
            BigDecimal precioUnitario, BigDecimal subtotal) { }

    public record PagoVista(String referencia, BigDecimal importe, LocalDateTime procesadoEn,
            String metodo, Pago.Estado estado) { }
}
