package com.farmared.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.Anulacion;

public interface AnulacionRepository extends JpaRepository<Anulacion, Long> {
}
