package com.proyecto.tienda.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class JuegoFormDTO {

    @NotBlank(message = "El título es obligatorio")
    @Size(max = 150, message = "El título no debe superar los 150 caracteres")
    private String titulo;

    @NotBlank(message = "La descripción no puede estar vacía")
    @Size(max = 10000, message = "La descripción admite hasta 10000 caracteres")
    private String descripcion;

    @NotNull(message = "El precio es obligatorio")
    @PositiveOrZero(message = "El precio debe ser 0 o mayor")
    @Digits(integer = 8, fraction = 2, message = "Usa hasta 8 cifras enteras y 2 decimales")
    private BigDecimal precio;

    @NotNull(message = "El stock es obligatorio")
    @Min(value = 0, message = "El stock no puede ser negativo")
    private Integer stock;

    @NotEmpty(message = "Debe seleccionar al menos una categoría")
    private List<@NotNull(message = "Selecciona una categoría válida")
            @Positive(message = "Selecciona una categoría válida") Long> categoriaIds;

    @NotEmpty(message = "Debe seleccionar al menos una plataforma")
    private List<@NotNull(message = "Selecciona una plataforma válida")
            @Positive(message = "Selecciona una plataforma válida") Long> plataformaIds;

    @NotNull(message = "La fecha de lanzamiento es obligatoria")
    private LocalDate fechaLanzamiento;

    @Size(max = 255, message = "La URL de la imagen es demasiado larga")
    private String imagenUrl;
}