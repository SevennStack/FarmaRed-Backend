package com.farmared.dominio.excepcion;

/** Un producto dado de baja no se vende ni recibe lotes (RN-14). */
public class ProductoInactivoException extends ReglaNegocioException {

    public ProductoInactivoException(String producto) {
        super("PRODUCTO_INACTIVO", "El producto " + producto + " está inactivo.");
    }
}
