package com.farmared.dominio.excepcion;

/** Se rechaza la venta cuando el producto solo tiene unidades en lotes vencidos. */
public class LotesVencidosException extends ReglaNegocioException {

    public LotesVencidosException(String producto, String sucursal) {
        super("LOTES_VENCIDOS", "No se puede registrar la venta de " + producto
                + ": solo hay lotes vencidos disponibles en la sucursal " + sucursal + ".");
    }
}