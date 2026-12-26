package com.farmared.dominio.excepcion;

public class TurnoCerradoException extends ReglaNegocioException {

    public TurnoCerradoException() {
        super("TURNO_CERRADO", "Ya cerraste tu turno de hoy. No puedes registrar otra venta.");
    }
}
