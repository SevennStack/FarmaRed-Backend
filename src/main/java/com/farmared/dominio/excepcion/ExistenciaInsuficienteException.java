package com.farmared.dominio.excepcion;

/** Se pidieron mas unidades de las que la sucursal tiene disponibles (RN-6). */
public class ExistenciaInsuficienteException extends ReglaNegocioException {

    public ExistenciaInsuficienteException(String producto, String sucursal, long existencia) {
        super("EXISTENCIA_INSUFICIENTE", "Existencia insuficiente de " + producto + " en la sucursal " + sucursal
                + ". Unidades disponibles: " + existencia + ".");
    }
}
