package com.farmared.repositorio;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmared.dominio.modelo.Venta;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    @Query(value = "select exists (select 1 from cierre_turno where cajero_id = :cajeroId and fecha = :fecha)",
            nativeQuery = true)
    boolean turnoCerrado(@Param("cajeroId") Long cajeroId, @Param("fecha") LocalDate fecha);
}
