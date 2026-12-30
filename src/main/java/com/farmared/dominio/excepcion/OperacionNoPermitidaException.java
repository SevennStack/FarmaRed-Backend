package com.farmared.dominio.excepcion;

/** El rol o la sucursal del usuario no le permiten hacer la operación. */
public class OperacionNoPermitidaException extends ReglaNegocioException {

    public OperacionNoPermitidaException(String mensaje) {
        super("OPERACION_NO_PERMITIDA", mensaje);
    }
}
