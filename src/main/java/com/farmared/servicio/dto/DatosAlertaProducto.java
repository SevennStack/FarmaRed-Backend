package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.ExistenciaProducto;
import com.farmared.dominio.modelo.Producto;

/** @param existencia unidades vigentes en la sucursal; no cuenta las vencidas */
public record DatosAlertaProducto(Long id, String codigo, String nombre, String presentacion, long existencia,
        int existenciaMinima) {

    public DatosAlertaProducto(ExistenciaProducto existencia) {
        this(existencia.producto(), existencia.existencia());
    }

    private DatosAlertaProducto(Producto producto, long existencia) {
        this(producto.getId(), producto.getCodigo(), producto.getNombre(), producto.getPresentacion(), existencia,
                producto.getExistenciaMinima());
    }
}
