package com.farmared.dominio.modelo;

/**
 * Unidades de un producto en una sucursal.
 *
 * @param existencia solo las vigentes: las vencidas no se pueden vender (RN-2)
 */
public record ExistenciaProducto(Producto producto, long existencia) {

    /** También se avisa con la existencia igual al mínimo. */
    public boolean bajoElMinimo() {
        return existencia <= producto.getExistenciaMinima();
    }
}
