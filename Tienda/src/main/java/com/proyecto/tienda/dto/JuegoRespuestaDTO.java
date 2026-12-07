package com.proyecto.tienda.dto;

import com.proyecto.tienda.model.Juego;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record JuegoRespuestaDTO(Long id, String titulo, String descripcion, BigDecimal precio, Integer stock,
        String imagenUrl, LocalDate fechaLanzamiento, List<ReferenciaCatalogoDTO> categorias,
        List<ReferenciaCatalogoDTO> plataformas) {
    public static JuegoRespuestaDTO de(Juego juego) {
        var orden = Comparator.comparing(ReferenciaCatalogoDTO::nombre).thenComparing(ReferenciaCatalogoDTO::id);
        var categorias = juego.getCategorias().stream().map(c -> new ReferenciaCatalogoDTO(c.getId(), c.getNombre()))
                .sorted(orden).toList();
        var plataformas = juego.getPlataformas().stream().map(p -> new ReferenciaCatalogoDTO(p.getId(), p.getNombre()))
                .sorted(orden).toList();
        return new JuegoRespuestaDTO(juego.getId(), juego.getTitulo(), juego.getDescripcion(), juego.getPrecio(),
                juego.getStock(), juego.getImagenUrl(), juego.getFechaLanzamiento(), categorias, plataformas);
    }
}
