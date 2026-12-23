package com.farmared.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Proveedor;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    boolean existsByNitIgnoreCase(String nit);

    List<Proveedor> findAllByOrderByNombre();
}
