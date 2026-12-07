package com.proyecto.tienda.dto;

import java.math.BigDecimal;
import java.util.List;

public record CarritoResumen(List<CarritoItemDTO> items, BigDecimal total, int unidades, boolean ajustado) {
    public static final CarritoResumen VACIO = new CarritoResumen(List.of(), BigDecimal.ZERO, 0, false);
}
