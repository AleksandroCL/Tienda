package com.proyecto.tienda.validation;

import com.proyecto.tienda.dto.UsuarioRegistroDTO;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

@Component
public class RegistroValidator implements Validator {
    @Override
    public boolean supports(Class<?> type) {
        return UsuarioRegistroDTO.class.isAssignableFrom(type);
    }

    @Override
    public void validate(Object target, Errors errors) {
        UsuarioRegistroDTO usuario = (UsuarioRegistroDTO) target;
        if (!errors.hasFieldErrors("confirmarPassword")
                && !Objects.equals(usuario.getPassword(), usuario.getConfirmarPassword())) {
            errors.rejectValue("confirmarPassword", "coincidencia", "Las contraseñas no coinciden.");
        }
    }
}
