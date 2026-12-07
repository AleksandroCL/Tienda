package com.proyecto.tienda.dto;

import java.math.BigDecimal;

public record ResumenVentas(BigDecimal total, BigDecimal hoy, BigDecimal mes, long confirmados,
        long pendientes, long pagosRechazados, long unidades, BigDecimal promedio) { }
