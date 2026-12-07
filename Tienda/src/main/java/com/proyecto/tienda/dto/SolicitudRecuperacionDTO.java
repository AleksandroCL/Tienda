package com.proyecto.tienda.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import lombok.Getter;

@Getter
public class SolicitudRecuperacionDTO {
    @NotBlank(message = "Escribe tu correo electrónico.")
    @Email(message = "Escribe un correo electrónico válido.")
    @Size(max = 150, message = "El correo admite hasta 150 caracteres.")
    private String email;

    public void setEmail(String email) {
        this.email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
