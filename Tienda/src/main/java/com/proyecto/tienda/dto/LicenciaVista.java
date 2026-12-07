package com.proyecto.tienda.dto;

import java.time.LocalDateTime;

public record LicenciaVista(Long id, String titulo, String imagenUrl, String plataformas,
        LocalDateTime adquiridoEn, String numeroPedido) { }
