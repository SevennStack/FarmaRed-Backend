package com.farmared.repositorio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Sesion;

public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    List<Sesion> findByUsuarioIdAndFechaCierreIsNull(Long usuarioId);
}
