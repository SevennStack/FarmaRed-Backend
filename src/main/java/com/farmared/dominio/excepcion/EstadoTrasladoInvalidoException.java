package com.farmared.dominio.excepcion;

/** El traslado no esta en el estado que la operacion necesita (RN-5). */
public class EstadoTrasladoInvalidoException extends ReglaNegocioException {

    public EstadoTrasladoInvalidoException(String mensaje) {
        super("ESTADO_TRASLADO_INVALIDO", mensaje);
    }
}
