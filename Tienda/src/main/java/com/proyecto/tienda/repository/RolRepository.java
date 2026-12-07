package com.proyecto.tienda.repository;

import com.proyecto.tienda.model.Rol;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface RolRepository extends JpaRepository<Rol, Long> {

    // Spring Data JPA crea la consulta SQL automáticamente gracias a este nombre
    Optional<Rol> findByNombre(String nombre);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rol r where r.nombre = 'ADMIN'")
    Optional<Rol> bloquearRolAdministrador();

}
