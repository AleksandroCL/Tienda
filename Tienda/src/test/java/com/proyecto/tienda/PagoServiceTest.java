package com.proyecto.tienda;

import static org.junit.jupiter.api.Assertions.*;

import com.proyecto.tienda.model.Juego;
import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import com.proyecto.tienda.model.Usuario;
import com.proyecto.tienda.service.PagoService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PagoServiceTest {
    @ParameterizedTest
    @CsvSource({"CREDITO_PRUEBA,APROBADO", "DEBITO_PRUEBA,RECHAZADO"})
    void procesaSoloLosEscenariosDefinidosYUsaElImporteDelPedido(Pago.Metodo metodo, Pago.Estado estado) {
        var servicio = new PagoService();
        var fecha = LocalDateTime.of(2026, 12, 6, 20, 0);
        var pedido = new Pedido("GH-PRUEBA", new Usuario(), fecha);
        pedido.incluir(Juego.builder().id(3L).titulo("Juego QA").precio(new BigDecimal("29.90")).stock(5).build(),
                2, "PC");
        var pago = servicio.procesar(pedido, metodo, fecha);
        assertEquals(estado, pago.getEstado());
        assertEquals(metodo, pago.getMetodo());
        assertEquals(new BigDecimal("59.80"), pago.getImporte());
        assertSame(pedido, pago.getPedido());
        assertEquals(fecha, pago.getProcesadoEn());
        assertNotEquals(pago.getReferencia(), servicio.procesar(pedido, metodo, fecha).getReferencia());
    }
}
