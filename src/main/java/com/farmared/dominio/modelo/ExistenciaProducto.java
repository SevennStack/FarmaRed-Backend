package com.farmared.dominio.modelo;

/**
 * Unidades de un producto en una sucursal.
 *
 * @param existencia solo las vigentes: las vencidas no se pueden vender (RN-2)
 */
public record ExistenciaProducto(Producto producto, long existencia) {

    /** Con la existencia igual al mínimo todavía no se avisa (RN-17). */
    public boolean bajoElMinimo() {
        return existencia < producto.getExistenciaMinima();
    }
}
