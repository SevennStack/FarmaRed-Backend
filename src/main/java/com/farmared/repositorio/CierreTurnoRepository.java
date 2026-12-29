package com.farmared.repositorio;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.CierreTurno;

public interface CierreTurnoRepository extends JpaRepository<CierreTurno, Long> {

    Optional<CierreTurno> findByCajero_IdAndFecha(Long cajeroId, LocalDate fecha);

    boolean existsByCajero_IdAndFecha(Long cajeroId, LocalDate fecha);
}
