package com.farmared.dominio.excepcion;

/** La venta ya fue anulada y sus existencias no deben devolverse otra vez. */
public class VentaYaAnuladaException extends ReglaNegocioException {

    public VentaYaAnuladaException() {
        super("VENTA_YA_ANULADA", "La venta ya está anulada.");
    }
}
