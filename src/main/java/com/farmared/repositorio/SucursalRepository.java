package com.farmared.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Sucursal;

public interface SucursalRepository extends JpaRepository<Sucursal, Long> {
}
