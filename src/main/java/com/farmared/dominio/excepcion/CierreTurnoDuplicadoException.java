package com.farmared.dominio.excepcion;

public class CierreTurnoDuplicadoException extends ReglaNegocioException {

    public CierreTurnoDuplicadoException() {
        super("CIERRE_TURNO_DUPLICADO", "Ya existe un cierre para esta fecha.");
    }
}
