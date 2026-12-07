package com.proyecto.tienda.dto;

import com.proyecto.tienda.validation.ContrasenaValida;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RestablecerPasswordDTO {
    @NotBlank(message = "Abre el enlace del correo o solicita uno nuevo.")
    @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "El enlace no es válido. Solicita uno nuevo.")
    private String token;

    @ContrasenaValida
    private String password;

    @NotBlank(message = "Confirma tu contraseña.")
    private String confirmarPassword;
}
