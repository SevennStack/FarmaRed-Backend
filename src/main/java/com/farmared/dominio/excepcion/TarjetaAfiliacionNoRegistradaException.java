package com.farmared.dominio.excepcion;

/** Solicita confirmación antes de registrar una tarjeta de afiliación desconocida. */
public class TarjetaAfiliacionNoRegistradaException extends ReglaNegocioException {

    public TarjetaAfiliacionNoRegistradaException() {
        super("TARJETA_NO_REGISTRADA",
                "La tarjeta de afiliación no está registrada. Confirma si deseas registrarla como activa.");
    }
}