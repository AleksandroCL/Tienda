package com.proyecto.tienda.controller;

import com.proyecto.tienda.dto.UsuarioRegistroDTO;
import com.proyecto.tienda.exception.CampoInvalidoException;
import com.proyecto.tienda.service.UsuarioService;
import com.proyecto.tienda.validation.RegistroValidator;
import org.springframework.web.bind.WebDataBinder;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/auth")
public class AuthController {
    private final UsuarioService usuarios;
    private final RegistroValidator validador;

    public AuthController(UsuarioService usuarios, RegistroValidator validador) {
        this.usuarios = usuarios;
        this.validador = validador;
    }

    @InitBinder("usuarioDTO")
    void configurarValidacion(WebDataBinder binder) {
        binder.addValidators(validador);
    }

    @GetMapping("/login")
    public String mostrarLogin() { return "auth/login"; }

    @GetMapping("/registro")
    public String mostrarRegistro(Model model) {
        model.addAttribute("usuarioDTO", new UsuarioRegistroDTO());
        return "auth/registro";
    }

    @PostMapping("/registro")
    public String procesarRegistro(@Valid @ModelAttribute("usuarioDTO") UsuarioRegistroDTO dto, BindingResult result) {
        if (!result.hasErrors()) {
            try {
                usuarios.registrarUsuario(dto);
                return "redirect:/auth/login?exito";
            } catch (CampoInvalidoException e) {
                result.rejectValue(e.getCampo(), "invalido", e.getMessage());
            } catch (DataIntegrityViolationException e) {
                result.rejectValue("email", "duplicado", "No se pudo registrar ese correo. Comprueba si ya tienes una cuenta.");
            }
        }
        dto.setPassword(null);
        dto.setConfirmarPassword(null);
        return "auth/registro";
    }
}
