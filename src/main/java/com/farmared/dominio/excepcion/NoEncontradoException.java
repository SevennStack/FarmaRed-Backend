package com.farmared.dominio.excepcion;

/** El registro solicitado no existe. */
public class NoEncontradoException extends ReglaNegocioException {

    public NoEncontradoException(String mensaje) {
        super("NO_ENCONTRADO", mensaje);
    }
}
