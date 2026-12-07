package com.proyecto.tienda.service;

import com.proyecto.tienda.dto.CarritoItemDTO;
import com.proyecto.tienda.dto.CarritoResumen;
import com.proyecto.tienda.exception.RecursoNoEncontradoException;
import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.repository.JuegoRepository;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

@Service
public class CarritoService {
    private static final String CARRITO_SESSION = "CARRITO";
    private final JuegoRepository juegos;

    public CarritoService(JuegoRepository juegos) {
        this.juegos = juegos;
    }

    public void agregar(Long id, HttpSession session) {
        sumarUnidad(id, session, false);
    }

    public void aumentar(Long id, HttpSession session) {
        sumarUnidad(id, session, true);
    }

    private void sumarUnidad(Long id, HttpSession session, boolean soloExistente) {
        synchronized (WebUtils.getSessionMutex(session)) {
            var carrito = copiarCarrito(session);
            int cantidad = carrito.getOrDefault(id, 0);
            if (soloExistente && cantidad == 0) return;

            var juego = juegos.findById(id)
                    .orElseThrow(() -> new RecursoNoEncontradoException("El juego solicitado no existe."));
            int stock = stockDisponible(juego);
            if (stock == 0) throw new IllegalStateException("El juego no tiene stock disponible.");
            if (cantidad >= stock) {
                throw new IllegalStateException("El stock disponible es de " + stock + " unidades.");
            }

            carrito.put(id, cantidad + 1);
            guardar(session, carrito);
        }
    }

    public void disminuir(Long id, HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            var carrito = copiarCarrito(session);
            carrito.computeIfPresent(id, (juego, cantidad) -> cantidad > 1 ? cantidad - 1 : null);
            guardar(session, carrito);
        }
    }

    public void eliminar(Long id, HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            var carrito = copiarCarrito(session);
            carrito.remove(id);
            guardar(session, carrito);
        }
    }

    public void vaciar(HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            session.removeAttribute(CARRITO_SESSION);
        }
    }

    public Map<Long, Integer> cantidades(HttpSession session) {
        if (session == null) return Map.of();
        synchronized (WebUtils.getSessionMutex(session)) {
            return Map.copyOf(copiarCarrito(session));
        }
    }

    public CarritoResumen resumen(HttpSession session) {
        if (session == null) return CarritoResumen.VACIO;
        synchronized (WebUtils.getSessionMutex(session)) {
            var carrito = copiarCarrito(session);
            if (carrito.isEmpty()) return CarritoResumen.VACIO;

            var juegosPorId = juegos.findAllById(carrito.keySet()).stream()
                    .collect(Collectors.toMap(Juego::getId, Function.identity()));
            var depurado = new LinkedHashMap<Long, Integer>();
            var items = new ArrayList<CarritoItemDTO>();
            var total = BigDecimal.ZERO;
            int unidades = 0;
            for (var entrada : carrito.entrySet()) {
                var juego = juegosPorId.get(entrada.getKey());
                int cantidad = juego == null ? 0 : Math.min(entrada.getValue(), stockDisponible(juego));
                if (cantidad <= 0) continue;

                depurado.put(juego.getId(), cantidad);
                var item = new CarritoItemDTO(juego.getId(), juego.getTitulo(), juego.getImagenUrl(), juego.getPrecio(),
                        cantidad, stockDisponible(juego));
                items.add(item);
                total = total.add(item.getSubtotal());
                unidades += cantidad;
            }

            boolean ajustado = !carrito.equals(depurado);
            if (ajustado) guardar(session, depurado);
            return new CarritoResumen(List.copyOf(items), total, unidades, ajustado);
        }
    }

    private int stockDisponible(Juego juego) {
        return juego.getStock() == null ? 0 : Math.max(0, juego.getStock());
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Integer> copiarCarrito(HttpSession session) {
        var carrito = (Map<Long, Integer>) session.getAttribute(CARRITO_SESSION);
        return carrito == null ? new LinkedHashMap<>() : new LinkedHashMap<>(carrito);
    }

    private void guardar(HttpSession session, Map<Long, Integer> carrito) {
        if (carrito.isEmpty()) session.removeAttribute(CARRITO_SESSION);
        else session.setAttribute(CARRITO_SESSION, carrito);
    }
}
