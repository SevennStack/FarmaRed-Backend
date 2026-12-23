package com.farmared.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuario(String nombreUsuario);

    boolean existsByRol(Rol rol);
}
