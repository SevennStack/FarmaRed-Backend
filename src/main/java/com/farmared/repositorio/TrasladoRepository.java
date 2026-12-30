package com.farmared.repositorio;

import java.time.LocalDateTime;
import java.util.Collection;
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

    @EntityGraph(attributePaths = {"producto", "origen", "destino"})
    Page<Traslado> findByDestinoId(Long destinoId, Pageable pagina);

    @EntityGraph(attributePaths = {"producto", "origen", "destino"})
    Page<Traslado> findByDestinoIdAndEstado(Long destinoId, EstadoTraslado estado, Pageable pagina);

    @EntityGraph(attributePaths = {"producto", "origen", "destino"})
    Page<Traslado> findByEstadoIn(Collection<EstadoTraslado> estados, Pageable pagina);

    @Query(value = """
            select new com.farmared.repositorio.TrasladoReporte(
                t.id, t.producto.id, t.producto.nombre, t.origen.id, t.origen.nombre,
                t.destino.id, t.destino.nombre, t.cantidad, t.estado,
                (select max(c.fechaHora) from CambioEstadoTraslado c where c.traslado.id = t.id))
            from Traslado t
            where t.estado in :estados
              and (:filtrarDesde = false or
                  (select max(c.fechaHora) from CambioEstadoTraslado c where c.traslado.id = t.id) >= :desde)
              and (:filtrarHasta = false or
                  (select max(c.fechaHora) from CambioEstadoTraslado c where c.traslado.id = t.id) <= :hasta)
            order by t.id desc
            """, countQuery = """
            select count(t)
            from Traslado t
            where t.estado in :estados
              and (:filtrarDesde = false or
                  (select max(c.fechaHora) from CambioEstadoTraslado c where c.traslado.id = t.id) >= :desde)
              and (:filtrarHasta = false or
                  (select max(c.fechaHora) from CambioEstadoTraslado c where c.traslado.id = t.id) <= :hasta)
            """)
    Page<TrasladoReporte> buscarParaReporte(@Param("estados") Collection<EstadoTraslado> estados,
            @Param("filtrarDesde") boolean filtrarDesde, @Param("desde") LocalDateTime desde,
            @Param("filtrarHasta") boolean filtrarHasta, @Param("hasta") LocalDateTime hasta, Pageable pagina);

    /** Bloquea la fila, para que dos solicitudes a la vez no cambien el mismo traslado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Traslado t where t.id = :id")
    Optional<Traslado> buscarParaCambiarEstado(@Param("id") Long id);
}
