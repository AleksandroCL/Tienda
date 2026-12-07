package com.proyecto.tienda.service;

import com.proyecto.tienda.model.Pago;
import com.proyecto.tienda.model.Pedido;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PagoService {
    public Pago procesar(Pedido pedido, Pago.Metodo metodo, LocalDateTime momento) {
        Pago.Estado estado = switch (metodo) {
            case CREDITO_PRUEBA -> Pago.Estado.APROBADO;
            case DEBITO_PRUEBA -> Pago.Estado.RECHAZADO;
        };
        return new Pago(pedido, UUID.randomUUID().toString(), momento, metodo, estado);
    }
}
