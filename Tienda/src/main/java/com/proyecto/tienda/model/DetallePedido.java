package com.proyecto.tienda.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "detalle_pedido")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DetallePedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "juego_id", nullable = false)
    private Juego juego;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String plataformas;

    @Column(length = 255)
    private String imagenUrl;

    @Column(nullable = false)
    private int cantidad;

    @Column(nullable = false)
    private int stockCotizado;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    DetallePedido(Pedido pedido, Juego juego, int cantidad, String plataformas) {
        this.pedido = pedido;
        this.juego = juego;
        this.titulo = juego.getTitulo();
        this.plataformas = plataformas;
        this.imagenUrl = juego.getImagenUrl();
        this.cantidad = cantidad;
        this.stockCotizado = juego.getStock();
        this.precioUnitario = juego.getPrecio();
        this.subtotal = precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }
}
