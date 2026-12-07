package com.proyecto.tienda.controller.api;

import com.proyecto.tienda.dto.JuegoFormDTO;
import com.proyecto.tienda.dto.JuegoRespuestaDTO;
import com.proyecto.tienda.service.JuegoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/juegos")
public class JuegoRestController {
    private final JuegoService juegos;

    public JuegoRestController(JuegoService juegos) {
        this.juegos = juegos;
    }

    @GetMapping
    public Pagina listar(@RequestParam(required = false) String buscar,
            @RequestParam(required = false) Long categoriaId, @RequestParam(required = false) Long plataformaId,
            @RequestParam(defaultValue = "0") int page) {
        var resultado = juegos.listar(buscar, categoriaId, plataformaId, page).map(JuegoRespuestaDTO::de);
        return new Pagina(resultado.getContent(), resultado.getNumber(), resultado.getTotalPages(), resultado.getTotalElements());
    }

    @GetMapping("/{id}")
    public JuegoRespuestaDTO obtener(@PathVariable Long id) {
        return JuegoRespuestaDTO.de(juegos.obtener(id));
    }

    @PostMapping
    public ResponseEntity<JuegoRespuestaDTO> crear(@Valid @RequestBody JuegoFormDTO dto) {
        var juego = JuegoRespuestaDTO.de(juegos.guardar(null, dto));
        return ResponseEntity.created(URI.create("/api/juegos/" + juego.id())).body(juego);
    }

    @PutMapping("/{id}")
    public JuegoRespuestaDTO editar(@PathVariable Long id, @Valid @RequestBody JuegoFormDTO dto) {
        return JuegoRespuestaDTO.de(juegos.guardar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        juegos.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    public record Pagina(List<JuegoRespuestaDTO> juegos, int pagina, int totalPaginas, long totalResultados) { }
}
