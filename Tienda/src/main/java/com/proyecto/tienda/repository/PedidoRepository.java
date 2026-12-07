package com.proyecto.tienda.repository;

import com.proyecto.tienda.model.Pedido;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id and p.usuario.id = :usuario")
    Optional<Pedido> bloquearPropio(@Param("id") Long id, @Param("usuario") Long usuario);

    List<Pedido> findByUsuarioIdAndEstadoOrderByIdDesc(Long usuario, Pedido.Estado estado);

    Optional<Pedido> findFirstByUsuarioIdAndEstadoOrderByIdDesc(Long usuario, Pedido.Estado estado);

    Page<Pedido> findByUsuarioId(Long usuario, Pageable pagina);

    @EntityGraph(attributePaths = {"usuario", "detalles"})
    Optional<Pedido> findByIdAndUsuarioId(Long id, Long usuario);

    @EntityGraph(attributePaths = {"usuario", "detalles"})
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarDetalle(@Param("id") Long id);

    @Query(value = """
            select p from Pedido p join fetch p.usuario u
            where (:texto is null or lower(p.numero) like :texto or lower(u.nombre) like :texto or lower(u.email) like :texto)
              and (:estado is null or p.estado = :estado)
              and (:desde is null or p.creadoEn >= :desde) and (:hasta is null or p.creadoEn < :hasta)
            """, countQuery = """
            select count(p) from Pedido p join p.usuario u
            where (:texto is null or lower(p.numero) like :texto or lower(u.nombre) like :texto or lower(u.email) like :texto)
              and (:estado is null or p.estado = :estado)
              and (:desde is null or p.creadoEn >= :desde) and (:hasta is null or p.creadoEn < :hasta)
            """)
    Page<Pedido> buscarAdmin(@Param("texto") String texto, @Param("estado") Pedido.Estado estado,
            @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta, Pageable pagina);

    @EntityGraph(attributePaths = "usuario")
    List<Pedido> findTop5ByOrderByIdDesc();

    long countByEstado(Pedido.Estado estado);

    @Query("""
            select coalesce(sum(p.total), 0) as total,
                   coalesce(sum(case when p.confirmadoEn >= :dia then p.total else 0 end), 0) as hoy,
                   coalesce(sum(case when p.confirmadoEn >= :mes then p.total else 0 end), 0) as mes,
                   count(p) as cantidad
            from Pedido p where p.estado = :estado
              and exists (select a.id from Pago a where a.pedido = p and a.estado = :aprobado)
            """)
    Importes ventas(@Param("estado") Pedido.Estado confirmado, @Param("aprobado") com.proyecto.tienda.model.Pago.Estado aprobado,
            @Param("dia") LocalDateTime dia, @Param("mes") LocalDateTime mes);

    interface Importes {
        BigDecimal getTotal();
        BigDecimal getHoy();
        BigDecimal getMes();
        long getCantidad();
    }
}
