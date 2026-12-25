package com.farmared.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Traslado;

public interface TrasladoRepository extends JpaRepository<Traslado, Long> {
}
