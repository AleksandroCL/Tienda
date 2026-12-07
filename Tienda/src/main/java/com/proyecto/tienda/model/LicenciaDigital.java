package com.proyecto.tienda.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "licencias_digitales", uniqueConstraints = @UniqueConstraint(columnNames = {"detalle_id", "unidad"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LicenciaDigital {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "detalle_id", nullable = false)
    private DetallePedido detalle;

    @Column(nullable = false)
    private int unidad;

    @Column(nullable = false, unique = true, length = 24)
    private String codigo;

    public LicenciaDigital(DetallePedido detalle, int unidad, String codigo) {
        this.detalle = detalle;
        this.unidad = unidad;
        this.codigo = codigo;
    }
}
