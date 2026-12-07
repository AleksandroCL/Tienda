package com.proyecto.tienda.controller.api;

import com.proyecto.tienda.dto.PlataformaFormDTO;
import com.proyecto.tienda.dto.ReferenciaCatalogoDTO;
import com.proyecto.tienda.model.Plataforma;
import com.proyecto.tienda.service.PlataformaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/plataformas")
public class PlataformaRestController {
    private final PlataformaService servicio;

    public PlataformaRestController(PlataformaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ReferenciaCatalogoDTO> listar() {
        return servicio.listar().stream().map(this::respuesta).toList();
    }

    @GetMapping("/{id}")
    public ReferenciaCatalogoDTO obtener(@PathVariable Long id) {
        return respuesta(servicio.obtenerPlataformaPorId(id));
    }

    @PostMapping
    public ResponseEntity<ReferenciaCatalogoDTO> crear(@Valid @RequestBody PlataformaFormDTO dto) {
        var recurso = respuesta(servicio.guardar(null, dto));
        return ResponseEntity.created(URI.create("/api/plataformas/" + recurso.id())).body(recurso);
    }

    @PutMapping("/{id}")
    public ReferenciaCatalogoDTO editar(@PathVariable Long id, @Valid @RequestBody PlataformaFormDTO dto) {
        return respuesta(servicio.guardar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminarPlataforma(id);
        return ResponseEntity.noContent().build();
    }

    private ReferenciaCatalogoDTO respuesta(Plataforma entidad) {
        return new ReferenciaCatalogoDTO(entidad.getId(), entidad.getNombre());
    }
}
