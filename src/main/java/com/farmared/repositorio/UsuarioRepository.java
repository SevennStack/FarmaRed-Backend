package com.farmared.repositorio;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuarioAndIdNot(String nombreUsuario, Long id);

    boolean existsByRol(Rol rol);

    @EntityGraph(attributePaths = "sucursal")
    List<Usuario> findAllByOrderByNombreCompleto();

    /** Bloquea las filas, para que dos solicitudes a la vez no desactiven a los dos últimos administradores. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Usuario> findByRolAndActivoTrue(Rol rol);
}
