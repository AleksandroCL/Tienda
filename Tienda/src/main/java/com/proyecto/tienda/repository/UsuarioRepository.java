package com.proyecto.tienda.repository;

import com.proyecto.tienda.model.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquearPorId(@Param("id") Long id);

    @Query("select u.id from Usuario u where lower(trim(u.email)) = lower(:email)")
    Optional<Long> buscarIdPorEmail(@Param("email") String email);

    @Query("select u from Usuario u where lower(trim(u.email)) = lower(:email)")
    Optional<Usuario> findByEmail(@Param("email") String email);

    // NUEVO: Búsqueda paginada ignorando mayúsculas/minúsculas
    Page<Usuario> findByNombreContainingIgnoreCaseOrEmailContainingIgnoreCase(String nombre, String email,
            Pageable pageable);

    // Cuenta cuántos usuarios tienen un rol específico
    long countByRolNombre(String nombre);
}