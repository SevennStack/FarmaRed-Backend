package com.farmared.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.farmared.dominio.modelo.CambioEstadoTraslado;

public interface CambioEstadoTrasladoRepository extends JpaRepository<CambioEstadoTraslado, Long> {

    /** Recupera los cambios de un traslado desde el más antiguo al más reciente. */
    @EntityGraph(attributePaths = "responsable")
    List<CambioEstadoTraslado> findByTraslado_IdOrderByFechaHoraAsc(Long trasladoId);
}
