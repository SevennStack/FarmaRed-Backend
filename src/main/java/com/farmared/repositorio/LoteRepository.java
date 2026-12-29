package com.farmared.repositorio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmared.dominio.modelo.Lote;

public interface LoteRepository extends JpaRepository<Lote, Long> {

    /** Lotes de los filtros indicados, con sus datos para el detalle de existencias. */
    @Query("""
            select l from Lote l
            join fetch l.producto
            join fetch l.sucursal
            join fetch l.proveedor
            where (:productoId is null or l.producto.id = :productoId)
                and (:sucursalId is null or l.sucursal.id = :sucursalId)
            order by l.fechaVencimiento, l.producto.id, l.sucursal.id, l.numero, l.id
            """)
    List<Lote> buscarExistencias(@Param("productoId") Long productoId, @Param("sucursalId") Long sucursalId);

    /** Bloquea la existencia vendible hasta registrar o revertir la venta. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select l from Lote l
            where l.sucursal.id = :sucursalId and l.producto.id = :productoId
                and l.fechaVencimiento >= :hoy and l.cantidad > 0
            order by l.fechaVencimiento, l.id
            """)
    List<Lote> buscarParaVenta(@Param("sucursalId") Long sucursalId, @Param("productoId") Long productoId,
            @Param("hoy") LocalDate hoy);

    /** Bloquea todos los lotes de origen, incluso agotados o vencidos, en el orden del alta de ventas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"producto", "sucursal"})
    @Query("""
            select l from Lote l
            where l.id in :ids
            order by l.producto.id, l.fechaVencimiento, l.id
            """)
    List<Lote> buscarParaRestaurar(@Param("ids") Collection<Long> ids);

    /**
     * Bloquea los lotes del producto en las dos sucursales de un traslado, incluso agotados o vencidos.
     * El orden por sucursal evita que dos traslados en sentidos opuestos se bloqueen entre sí.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select l from Lote l
            where l.producto.id = :productoId and l.sucursal.id in (:origenId, :destinoId)
            order by l.sucursal.id, l.fechaVencimiento, l.id
            """)
    List<Lote> buscarParaTrasladar(@Param("productoId") Long productoId, @Param("origenId") Long origenId,
            @Param("destinoId") Long destinoId);

    /** Detecta existencia vencida cuando no quedan lotes vendibles para el producto. */
    boolean existsBySucursal_IdAndProducto_IdAndFechaVencimientoBeforeAndCantidadGreaterThan(Long sucursalId,
            Long productoId, LocalDate fechaVencimiento, int cantidad);

    @Query("""
            select l from Lote l
            where l.sucursal.id = :sucursalId
                and (:texto = '' or lower(l.numero) like lower(concat('%', :texto, '%'))
                    or lower(l.producto.codigo) like lower(concat('%', :texto, '%'))
                    or lower(l.producto.nombre) like lower(concat('%', :texto, '%')))
                and (:proveedorId is null or l.proveedor.id = :proveedorId)
            """)
    Page<Lote> buscar(@Param("sucursalId") Long sucursalId, @Param("texto") String texto,
            @Param("proveedorId") Long proveedorId, Pageable pagina);

    boolean existsByProductoIdAndSucursalIdAndNumeroIgnoreCase(Long productoId, Long sucursalId, String numero);

    @Query("""
            select coalesce(sum(l.cantidad), 0) from Lote l
            where l.producto.id = :productoId and l.sucursal.id = :sucursalId""")
    Long sumarCantidad(@Param("productoId") Long productoId, @Param("sucursalId") Long sucursalId);

    /** Existencia que se puede trasladar: no cuenta los lotes vencidos antes de la fecha indicada. */
    @Query("""
            select coalesce(sum(l.cantidad), 0) from Lote l
            where l.producto.id = :productoId and l.sucursal.id = :sucursalId
                and l.fechaVencimiento >= :hoy""")
    Long sumarCantidadVigente(@Param("productoId") Long productoId, @Param("sucursalId") Long sucursalId,
            @Param("hoy") LocalDate hoy);

    /** Lotes con existencia que ya vencieron o que vencen hasta la fecha límite, primero el que vence antes. */
    @Query("""
            select l from Lote l join fetch l.producto p
            where l.sucursal.id = :sucursalId and l.cantidad > 0 and l.fechaVencimiento <= :limite
            order by l.fechaVencimiento, p.nombre, l.numero""")
    List<Lote> buscarAlertas(@Param("sucursalId") Long sucursalId, @Param("limite") LocalDate limite);

    /** Lotes con existencia que vencen entre las dos fechas, de una sucursal o de todas. El id evita empates al paginar. */
    @Query(value = """
            select l from Lote l join fetch l.producto p join fetch l.sucursal s
            where l.cantidad > 0 and l.fechaVencimiento between :desde and :hasta
                and (:sucursalId is null or s.id = :sucursalId)
            order by l.fechaVencimiento, s.nombre, p.nombre, l.numero, l.id
            """, countQuery = """
            select count(l) from Lote l
            where l.cantidad > 0 and l.fechaVencimiento between :desde and :hasta
                and (:sucursalId is null or l.sucursal.id = :sucursalId)
            """)
    Page<Lote> buscarPorVencer(@Param("sucursalId") Long sucursalId, @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta, Pageable pagina);

    @Query("""
            select p.id as id, p.codigo as codigo, p.nombre as nombre, p.presentacion as presentacion,
                p.precio as precio, p.requiereReceta as requiereReceta, sum(l.cantidad) as existencia
            from Lote l join l.producto p
            where l.sucursal.id = :sucursalId and l.fechaVencimiento >= :hoy and l.cantidad > 0
                and p.activo = true
                and (:texto = '' or locate(lower(:texto), lower(p.codigo)) > 0
                    or locate(lower(:texto), lower(p.nombre)) > 0)
            group by p.id, p.codigo, p.nombre, p.presentacion, p.precio, p.requiereReceta
            order by p.nombre, p.codigo
            """)
    List<ExistenciaParaVenta> buscarProductosParaVenta(@Param("sucursalId") Long sucursalId,
            @Param("hoy") LocalDate hoy, @Param("texto") String texto);

    interface ExistenciaParaVenta {
        Long getId();
        String getCodigo();
        String getNombre();
        String getPresentacion();
        BigDecimal getPrecio();
        boolean getRequiereReceta();
        Long getExistencia();
    }
}
