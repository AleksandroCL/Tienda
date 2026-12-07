package com.proyecto.tienda.repository;

import com.proyecto.tienda.model.Pago;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagoRepository extends JpaRepository<Pago, Long> {
    Optional<Pago> findByPedidoIdAndMetodo(Long pedido, Pago.Metodo metodo);
    List<Pago> findByPedidoIdOrderByIdDesc(Long pedido);
    long countByEstado(Pago.Estado estado);
}
