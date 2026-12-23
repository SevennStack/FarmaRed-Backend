package com.farmared.dominio.excepcion;

/** El token falta, venció, fue alterado o su sesión ya se cerró. */
public class SesionInvalidaException extends ReglaNegocioException {

    public SesionInvalidaException() {
        super("SESION_INVALIDA", "Inicia sesión para continuar.");
    }
}
