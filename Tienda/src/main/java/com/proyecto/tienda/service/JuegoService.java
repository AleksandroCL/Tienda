package com.proyecto.tienda.service;

import com.proyecto.tienda.dto.JuegoFormDTO;
import com.proyecto.tienda.exception.CampoInvalidoException;
import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.exception.RecursoNoEncontradoException;
import com.proyecto.tienda.model.Categoria;
import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.model.Plataforma;
import com.proyecto.tienda.repository.CategoriaRepository;
import com.proyecto.tienda.repository.DetallePedidoRepository;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.repository.PlataformaRepository;
import com.proyecto.tienda.validation.JuegoValidator;
import jakarta.validation.Valid;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@Transactional(readOnly = true)
public class JuegoService {
    private final JuegoRepository juegos;
    private final CategoriaRepository categorias;
    private final PlataformaRepository plataformas;
    private final JuegoValidator validador;
    private final DetallePedidoRepository detalles;

    public JuegoService(JuegoRepository juegos, CategoriaRepository categorias,
            PlataformaRepository plataformas, JuegoValidator validador, DetallePedidoRepository detalles) {
        this.juegos = juegos;
        this.categorias = categorias;
        this.plataformas = plataformas;
        this.validador = validador;
        this.detalles = detalles;
    }

    public Page<Juego> listar(String buscar, Long categoriaId, Long plataformaId, int pagina) {
        var orden = Sort.by("titulo", "id").ascending();
        var page = juegos.filtrarJuegos(buscar, categoriaId, plataformaId, PageRequest.of(Math.max(0, pagina), 12, orden));
        if (page.isEmpty()) return page;
        var datos = juegos.buscarConAsociaciones(page.stream().map(Juego::getId).toList()).stream()
                .collect(Collectors.toMap(Juego::getId, Function.identity()));
        return page.map(juego -> datos.get(juego.getId()));
    }

    public List<Juego> novedades() {
        var ids = juegos.findTop4ByOrderByIdDesc().stream().map(Juego::getId).toList();
        if (ids.isEmpty()) return List.of();
        var datos = juegos.buscarConAsociaciones(ids).stream().collect(Collectors.toMap(Juego::getId, Function.identity()));
        return ids.stream().map(datos::get).toList();
    }

    public Juego obtener(Long id) {
        return juegos.buscarDetalle(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El juego solicitado no existe."));
    }

    public JuegoFormDTO formulario(Long id) {
        var juego = obtener(id);
        var dto = new JuegoFormDTO();
        dto.setTitulo(juego.getTitulo());
        dto.setDescripcion(juego.getDescripcion());
        dto.setPrecio(juego.getPrecio());
        dto.setStock(juego.getStock());
        dto.setImagenUrl(juego.getImagenUrl());
        dto.setFechaLanzamiento(juego.getFechaLanzamiento());
        dto.setCategoriaIds(juego.getCategorias().stream().map(Categoria::getId).sorted().toList());
        dto.setPlataformaIds(juego.getPlataformas().stream().map(Plataforma::getId).sorted().toList());
        return dto;
    }

    @Transactional
    public Juego guardar(Long id, @Valid JuegoFormDTO dto) {
        var errores = new BeanPropertyBindingResult(dto, "juego");
        validador.validate(dto, errores);
        if (errores.getFieldError() != null) {
            var error = errores.getFieldError();
            throw new CampoInvalidoException(error.getField(), error.getDefaultMessage());
        }

        var seleccionCategorias = new HashSet<>(dto.getCategoriaIds());
        var nuevasCategorias = categorias.findAllById(seleccionCategorias);
        if (nuevasCategorias.size() != seleccionCategorias.size()) {
            throw new CampoInvalidoException("categoriaIds", "Alguna categoría ya no está disponible.");
        }
        var seleccionPlataformas = new HashSet<>(dto.getPlataformaIds());
        var nuevasPlataformas = plataformas.findAllById(seleccionPlataformas);
        if (nuevasPlataformas.size() != seleccionPlataformas.size()) {
            throw new CampoInvalidoException("plataformaIds", "Alguna plataforma ya no está disponible.");
        }

        Juego juego = id == null ? new Juego() : obtener(id);
        juego.setTitulo(dto.getTitulo().strip());
        juego.setDescripcion(dto.getDescripcion().strip());
        juego.setPrecio(dto.getPrecio());
        juego.setStock(dto.getStock());
        juego.setImagenUrl(dto.getImagenUrl() == null || dto.getImagenUrl().isBlank() ? null : dto.getImagenUrl().strip());
        juego.setFechaLanzamiento(dto.getFechaLanzamiento());
        juego.getCategorias().retainAll(nuevasCategorias);
        juego.getCategorias().addAll(nuevasCategorias);
        juego.getPlataformas().retainAll(nuevasPlataformas);
        juego.getPlataformas().addAll(nuevasPlataformas);
        return juegos.saveAndFlush(juego);
    }

    @Transactional
    public void eliminar(Long id) {
        var juego = obtener(id);
        if (detalles.existsByJuegoId(id)) {
            throw new ConflictoException("Este videojuego tiene pedidos asociados y debe conservarse en el historial.");
        }
        juegos.delete(juego);
        juegos.flush();
    }
}
