package com.proyecto.tienda.controller;

import com.proyecto.tienda.dto.JuegoFormDTO;
import com.proyecto.tienda.exception.CampoInvalidoException;
import com.proyecto.tienda.service.CategoriaService;
import com.proyecto.tienda.service.JuegoService;
import com.proyecto.tienda.service.PlataformaService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/juegos")
public class JuegoController {
    private final JuegoService juegos;
    private final CategoriaService categorias;
    private final PlataformaService plataformas;

    public JuegoController(JuegoService juegos, CategoriaService categorias, PlataformaService plataformas) {
        this.juegos = juegos;
        this.categorias = categorias;
        this.plataformas = plataformas;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String buscar,
            @RequestParam(required = false) Long categoriaId, @RequestParam(required = false) Long plataformaId,
            @RequestParam(defaultValue = "0") int page, Model model) {
        var resultado = juegos.listar(buscar, categoriaId, plataformaId, page);
        cargarOpciones(model);
        model.addAttribute("juegos", resultado.getContent());
        model.addAttribute("buscarActual", buscar);
        model.addAttribute("categoriaSeleccionada", categoriaId);
        model.addAttribute("plataformaSeleccionada", plataformaId);
        model.addAttribute("paginaActual", resultado.getNumber());
        model.addAttribute("totalPaginas", resultado.getTotalPages());
        model.addAttribute("totalResultados", resultado.getTotalElements());
        return "juegos/lista";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("juego", juegos.obtener(id));
        return "juegos/detalle";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("juegoDto", new JuegoFormDTO());
        return formulario(null, model);
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("juegoDto", juegos.formulario(id));
        return formulario(id, model);
    }

    @PostMapping("/nuevo")
    public String crear(@Valid @ModelAttribute("juegoDto") JuegoFormDTO dto, BindingResult result, Model model) {
        return guardar(null, dto, result, model);
    }

    @PostMapping("/editar/{id}")
    public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("juegoDto") JuegoFormDTO dto,
            BindingResult result, Model model) {
        return guardar(id, dto, result, model);
    }

    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Long id) {
        juegos.eliminar(id);
        return "redirect:/juegos";
    }

    private String guardar(Long id, JuegoFormDTO dto, BindingResult result, Model model) {
        if (!result.hasErrors()) {
            try {
                juegos.guardar(id, dto);
                return "redirect:/juegos";
            } catch (CampoInvalidoException e) {
                result.rejectValue(e.getCampo(), "invalido", e.getMessage());
            } catch (DataIntegrityViolationException e) {
                result.reject("guardar", "No se pudo guardar. Comprueba que las categorías y plataformas sigan disponibles.");
            }
        }
        return formulario(id, model);
    }

    private String formulario(Long id, Model model) {
        cargarOpciones(model);
        model.addAttribute("editando", id != null);
        model.addAttribute("juegoId", id);
        return "juegos/formulario";
    }

    private void cargarOpciones(Model model) {
        model.addAttribute("categorias", categorias.listar());
        model.addAttribute("plataformas", plataformas.listar());
    }
}
