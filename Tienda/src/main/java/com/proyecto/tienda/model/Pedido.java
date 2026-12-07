package com.proyecto.tienda.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pedidos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pedido {
    public enum Estado { PENDIENTE, CONFIRMADO, RECHAZADO, CANCELADO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 35)
    private String numero;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    private LocalDateTime confirmadoEn;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 12)
    private Estado estado;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    private List<DetallePedido> detalles = new ArrayList<>();

    public Pedido(String numero, Usuario usuario, LocalDateTime creadoEn) {
        this.numero = numero;
        this.usuario = usuario;
        this.creadoEn = creadoEn;
        this.estado = Estado.PENDIENTE;
        this.total = BigDecimal.ZERO;
    }

    public void incluir(Juego juego, int cantidad, String plataformas) {
        var detalle = new DetallePedido(this, juego, cantidad, plataformas);
        detalles.add(detalle);
        total = total.add(detalle.getSubtotal());
    }

    public void confirmar(LocalDateTime momento) {
        estado = Estado.CONFIRMADO;
        confirmadoEn = momento;
    }

    public void rechazar() {
        estado = Estado.RECHAZADO;
    }

    public void cancelar() {
        if (estado == Estado.PENDIENTE) estado = Estado.CANCELADO;
    }
}
