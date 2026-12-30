package com.farmared.repositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmared.dominio.modelo.Venta;
import com.farmared.dominio.modelo.Venta.Estado;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    @Query(value = "select exists (select 1 from cierre_turno where cajero_id = :cajeroId and fecha = :fecha)",
            nativeQuery = true)
    boolean turnoCerrado(@Param("cajeroId") Long cajeroId, @Param("fecha") LocalDate fecha);

    /** Serializa las anulaciones de la misma venta antes de comprobar su estado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.id = :id")
    Optional<Venta> buscarParaAnular(@Param("id") Long id);

    /** Lee solo la clave del cajero antes de adquirir los bloqueos en el orden cajero → venta. */
    @Query("select v.cajero.id from Venta v where v.id = :id")
    Optional<Long> buscarCajeroId(@Param("id") Long id);

    @Query("""
            select coalesce(sum(v.total), 0)
            from Venta v
            where v.cajero.id = :cajeroId
              and v.sucursal.id = :sucursalId
              and v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = :estado
            """)
    java.math.BigDecimal totalVendidoDelDia(@Param("cajeroId") Long cajeroId,
            @Param("sucursalId") Long sucursalId, @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta, @Param("estado") Estado estado);

    @EntityGraph(attributePaths = {"cajero", "anulacion", "anulacion.gerente"})
    @Query(value = """
            select v from Venta v
            where v.sucursal.id = :sucursalId
              and v.id = coalesce(:ventaId, v.id)
              and v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = coalesce(:estado, v.estado)
            """, countQuery = """
            select count(v) from Venta v
            where v.sucursal.id = :sucursalId
              and v.id = coalesce(:ventaId, v.id)
              and v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = coalesce(:estado, v.estado)
            """)
    Page<Venta> buscarDeSucursal(@Param("sucursalId") Long sucursalId, @Param("ventaId") Long ventaId,
            @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
            @Param("estado") Estado estado, Pageable pagina);

    @Query(value = """
            select new com.farmared.repositorio.VentaReporte(v.sucursal.id, v.sucursal.nombre,
                   count(v.id), coalesce(sum(v.total), 0))
            from Venta v
            where v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = :estado
            group by v.sucursal.id, v.sucursal.nombre
            order by v.sucursal.nombre
            """, countQuery = """
            select count(distinct v.sucursal.id)
            from Venta v
            where v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = :estado
            """)
    Page<VentaReporte> buscarReportePorSucursal(@Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta, @Param("estado") Estado estado, Pageable pagina);

    @Query(value = """
            select new com.farmared.repositorio.ProductoMasVendidoReporte(d.producto.id, d.producto.nombre,
                   sum(d.cantidad))
            from DetalleVenta d join d.venta v
            where v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = :estado
            group by d.producto.id, d.producto.nombre
            order by sum(d.cantidad) desc, d.producto.nombre
            """, countQuery = """
            select count(distinct d.producto.id)
            from DetalleVenta d join d.venta v
            where v.fechaHora >= :desde
              and v.fechaHora < :hasta
              and v.estado = :estado
            """)
    Page<ProductoMasVendidoReporte> buscarReporteProductosMasVendidos(@Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta, @Param("estado") Estado estado, Pageable pagina);

    @Query("""
            select d.id as detalleId, d.producto.id as productoId, d.cantidad as cantidadDetalle,
                   s.loteId as loteId, s.cantidad as cantidad
            from DetalleVenta d join d.salidas s
            where d.venta.id = :ventaId
            order by d.producto.id, s.loteId
            """)
    List<SalidaOriginal> buscarSalidasOriginales(@Param("ventaId") Long ventaId);

    interface SalidaOriginal {
        Long getDetalleId();
        Long getProductoId();
        Integer getCantidadDetalle();
        Long getLoteId();
        Integer getCantidad();
    }
}
