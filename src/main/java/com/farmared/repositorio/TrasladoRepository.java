package com.farmared.repositorio;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Traslado;

public interface TrasladoRepository extends JpaRepository<Traslado, Long> {

    @EntityGraph(attributePaths = {"producto", "origen", "destino"})
    Page<Traslado> findByOrigenIdAndEstado(Long origenId, EstadoTraslado estado, Pageable pagina);

    /** Bloquea la fila, para que dos solicitudes a la vez no aprueben y rechacen el mismo traslado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Traslado t where t.id = :id")
    Optional<Traslado> buscarParaCambiarEstado(@Param("id") Long id);
}
