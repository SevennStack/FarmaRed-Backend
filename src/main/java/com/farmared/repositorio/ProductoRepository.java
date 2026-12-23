package com.farmared.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
