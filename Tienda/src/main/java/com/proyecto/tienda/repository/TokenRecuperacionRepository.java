package com.proyecto.tienda.repository;

import com.proyecto.tienda.model.TokenRecuperacion;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {
    @Query("select t.usuarioId from TokenRecuperacion t where t.hashToken = :hash")
    Optional<Long> buscarUsuario(@Param("hash") String hash);
}
