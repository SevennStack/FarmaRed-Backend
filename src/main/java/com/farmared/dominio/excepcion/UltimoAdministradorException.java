package com.farmared.dominio.excepcion;

/** La operación dejaría al sistema sin quien lo administre. */
public class UltimoAdministradorException extends ReglaNegocioException {

    public UltimoAdministradorException() {
        super("ULTIMO_ADMINISTRADOR", "Debe quedar al menos un administrador general activo.");
    }
}
