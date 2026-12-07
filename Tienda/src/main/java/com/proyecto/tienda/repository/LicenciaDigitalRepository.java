package com.proyecto.tienda.repository;

import com.proyecto.tienda.dto.LicenciaVista;
import com.proyecto.tienda.model.LicenciaDigital;
import com.proyecto.tienda.model.Pedido;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LicenciaDigitalRepository extends JpaRepository<LicenciaDigital, Long> {
    @Query(value = """
            select new com.proyecto.tienda.dto.LicenciaVista(l.id, d.titulo, d.imagenUrl, d.plataformas,
                p.confirmadoEn, p.numero)
            from LicenciaDigital l join l.detalle d join d.pedido p
            where p.usuario.id = :propietario and p.estado = :estado
            """, countQuery = """
            select count(l) from LicenciaDigital l join l.detalle d join d.pedido p
            where p.usuario.id = :propietario and p.estado = :estado
            """)
    Page<LicenciaVista> biblioteca(@Param("propietario") Long propietario,
            @Param("estado") Pedido.Estado estado, Pageable pagina);

    @Query("""
            select l.codigo from LicenciaDigital l where l.id = :id
             and l.detalle.pedido.usuario.id = :propietario and l.detalle.pedido.estado = :estado
            """)
    Optional<String> codigoPropio(@Param("id") Long id, @Param("propietario") Long propietario,
            @Param("estado") Pedido.Estado estado);

    long countByDetallePedidoId(Long pedido);
}
