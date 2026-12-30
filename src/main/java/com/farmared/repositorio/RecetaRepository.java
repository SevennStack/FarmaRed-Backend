package com.farmared.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Receta;

/** Acceso a los datos de recetas asociadas a las ventas. */
public interface RecetaRepository extends JpaRepository<Receta, Long> {
}