package com.farmared.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
