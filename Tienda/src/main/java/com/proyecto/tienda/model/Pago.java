package com.proyecto.tienda.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pagos", uniqueConstraints = @UniqueConstraint(columnNames = {"pedido_id", "metodo"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pago {
    public enum Estado { APROBADO, RECHAZADO }
    public enum Metodo {
        CREDITO_PRUEBA("Tarjeta de crédito de prueba"),
        DEBITO_PRUEBA("Tarjeta de débito de prueba");

        @Getter private final String etiqueta;

        Metodo(String etiqueta) {
            this.etiqueta = etiqueta;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(nullable = false, unique = true, length = 36)
    private String referencia;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal importe;

    @Column(nullable = false)
    private LocalDateTime procesadoEn;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Metodo metodo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Estado estado;

    public Pago(Pedido pedido, String referencia, LocalDateTime procesadoEn, Metodo metodo, Estado estado) {
        this.pedido = pedido;
        this.referencia = referencia;
        this.importe = pedido.getTotal();
        this.procesadoEn = procesadoEn;
        this.metodo = metodo;
        this.estado = estado;
    }
}
