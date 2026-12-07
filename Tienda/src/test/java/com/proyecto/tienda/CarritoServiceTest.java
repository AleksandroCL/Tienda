package com.proyecto.tienda;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.repository.JuegoRepository;
import com.proyecto.tienda.service.CarritoService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class CarritoServiceTest {
    private final JuegoRepository juegos = mock(JuegoRepository.class);
    private final CarritoService carrito = new CarritoService(juegos);

    @Test
    void consultaDeVisitanteNoInicializaSesionNiConsultaMySql() {
        assertTrue(carrito.resumen(null).items().isEmpty());
        var session = new MockHttpSession();
        assertEquals(0, carrito.resumen(session).unidades());
        assertNull(session.getAttribute("CARRITO"));
        verifyNoInteractions(juegos);
    }

    @Test
    void ajustaStockYQuitaJuegosEliminadosEnUnaSolaConsulta() {
        var session = new MockHttpSession();
        session.setAttribute("CARRITO", Map.of(1L, 5, 2L, 2, 3L, 1));
        when(juegos.findAllById(any())).thenReturn(List.of(juego(1L, 2), juego(3L, 0)));
        var resumen = carrito.resumen(session);
        assertTrue(resumen.ajustado());
        assertEquals(2, resumen.unidades());
        assertEquals(new BigDecimal("39.80"), resumen.total());
        assertEquals(Map.of(1L, 2), session.getAttribute("CARRITO"));
        verify(juegos).findAllById(any());
        verifyNoMoreInteractions(juegos);
    }

    @Test
    void actualizacionesConcurrentesRespetanElStock() throws Exception {
        var session = new MockHttpSession();
        var juego = juego(1L, 3);
        when(juegos.findById(1L)).thenReturn(Optional.of(juego));
        when(juegos.findAllById(any())).thenReturn(List.of(juego));

        try (var pool = Executors.newFixedThreadPool(6)) {
            var solicitudes = IntStream.range(0, 12).mapToObj(i -> pool.submit(() -> {
                try {
                    carrito.agregar(1L, session);
                    return true;
                } catch (IllegalStateException e) {
                    return false;
                }
            })).toList();
            int exitos = 0;
            for (var solicitud : solicitudes) {
                if (solicitud.get(5, TimeUnit.SECONDS)) exitos++;
            }
            assertEquals(3, exitos);
        }
        assertEquals(3, carrito.resumen(session).unidades());
        carrito.disminuir(1L, session);
        assertEquals(2, carrito.resumen(session).unidades());
        carrito.eliminar(1L, session);
        assertNull(session.getAttribute("CARRITO"));
    }

    private Juego juego(long id, int stock) {
        return Juego.builder().id(id).titulo("Juego de prueba").precio(new BigDecimal("19.90")).stock(stock).build();
    }
}
