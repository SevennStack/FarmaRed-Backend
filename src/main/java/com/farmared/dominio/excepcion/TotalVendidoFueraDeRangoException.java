package com.farmared.dominio.excepcion;

public class TotalVendidoFueraDeRangoException extends ReglaNegocioException {

    public TotalVendidoFueraDeRangoException() {
        super("TOTAL_VENDIDO_FUERA_DE_RANGO",
                "El total vendido supera el máximo que puede almacenarse en un cierre de turno.");
    }
}
