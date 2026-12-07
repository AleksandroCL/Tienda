package com.proyecto.tienda.controller.api;

import com.proyecto.tienda.dto.CategoriaFormDTO;
import com.proyecto.tienda.dto.ReferenciaCatalogoDTO;
import com.proyecto.tienda.model.Categoria;
import com.proyecto.tienda.service.CategoriaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaRestController {
    private final CategoriaService servicio;

    public CategoriaRestController(CategoriaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ReferenciaCatalogoDTO> listar() {
        return servicio.listar().stream().map(this::respuesta).toList();
    }

    @GetMapping("/{id}")
    public ReferenciaCatalogoDTO obtener(@PathVariable Long id) {
        return respuesta(servicio.obtenerPorId(id));
    }

    @PostMapping
    public ResponseEntity<ReferenciaCatalogoDTO> crear(@Valid @RequestBody CategoriaFormDTO dto) {
        var recurso = respuesta(servicio.guardar(null, dto));
        return ResponseEntity.created(URI.create("/api/categorias/" + recurso.id())).body(recurso);
    }

    @PutMapping("/{id}")
    public ReferenciaCatalogoDTO editar(@PathVariable Long id, @Valid @RequestBody CategoriaFormDTO dto) {
        return respuesta(servicio.guardar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    private ReferenciaCatalogoDTO respuesta(Categoria entidad) {
        return new ReferenciaCatalogoDTO(entidad.getId(), entidad.getNombre());
    }
}
