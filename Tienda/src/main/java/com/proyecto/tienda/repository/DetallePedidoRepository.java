package com.proyecto.tienda.repository;

import com.proyecto.tienda.dto.JuegoVendido;
import com.proyecto.tienda.model.DetallePedido;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DetallePedidoRepository extends JpaRepository<DetallePedido, Long> {
    boolean existsByJuegoId(Long juegoId);

    @Query("""
            select coalesce(sum(d.cantidad), 0) from DetallePedido d
            where d.pedido.estado = CONFIRMADO
              and exists (select p.id from Pago p where p.pedido = d.pedido
                          and p.estado = APROBADO)
            """)
    long unidadesVendidas();

    @Query("""
            select new com.proyecto.tienda.dto.JuegoVendido(d.juego.titulo, sum(d.cantidad))
            from DetallePedido d
            where d.pedido.estado = CONFIRMADO
              and exists (select p.id from Pago p where p.pedido = d.pedido
                          and p.estado = APROBADO)
            group by d.juego.id, d.juego.titulo
            order by sum(d.cantidad) desc, d.juego.titulo asc, d.juego.id asc
            """)
    List<JuegoVendido> masVendidos(Pageable limite);
}
