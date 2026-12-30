package com.farmared.dominio.excepcion;

/** Ya existe un registro con un dato que debe ser único. */
public class DatoDuplicadoException extends ReglaNegocioException {

    public DatoDuplicadoException(String mensaje) {
        super("DATO_DUPLICADO", mensaje);
    }
}
