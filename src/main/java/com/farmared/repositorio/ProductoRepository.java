package com.farmared.repositorio;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmared.dominio.modelo.ExistenciaProducto;
import com.farmared.dominio.modelo.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    /** Un texto o una categoría vacíos no filtran. */
    @Query("""
            select p from Producto p
            where (:texto = '' or locate(lower(:texto), lower(p.codigo)) > 0
                    or locate(lower(:texto), lower(p.nombre)) > 0)
                and (:categoria = '' or p.categoria = :categoria)
            order by p.nombre, p.codigo""")
    List<Producto> buscar(@Param("texto") String texto, @Param("categoria") String categoria);

    @Query("select distinct p.categoria from Producto p order by p.categoria")
    List<String> buscarCategorias();

    /**
     * Existencia vigente de cada producto activo que ha tenido lotes en la sucursal. La fecha va dentro de la suma:
     * como filtro, ocultaría los productos a los que solo les quedan lotes vencidos.
     */
    @Query("""
            select new com.farmared.dominio.modelo.ExistenciaProducto(p,
                sum(case when l.fechaVencimiento >= :hoy then l.cantidad else 0 end))
            from Lote l join l.producto p
            where l.sucursal.id = :sucursalId and p.activo = true
            group by p
            order by p.nombre, p.codigo""")
    List<ExistenciaProducto> buscarExistencias(@Param("sucursalId") Long sucursalId, @Param("hoy") LocalDate hoy);
}
