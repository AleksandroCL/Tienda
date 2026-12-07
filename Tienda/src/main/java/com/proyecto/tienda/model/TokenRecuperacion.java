package com.proyecto.tienda.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tokens_recuperacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TokenRecuperacion {
    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false, unique = true, length = 64)
    private String hashToken;

    @Column(nullable = false)
    private LocalDateTime emitidoEn;

    @Column(nullable = false)
    private LocalDateTime venceEn;

    public TokenRecuperacion(Usuario usuario) {
        this.usuario = usuario;
    }

    public void renovar(String hash, LocalDateTime emitido, LocalDateTime vencimiento) {
        this.hashToken = hash;
        this.emitidoEn = emitido;
        this.venceEn = vencimiento;
    }
}
