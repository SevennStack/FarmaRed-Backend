package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.farmared.dominio.modelo.CierreTurno;
import com.farmared.dominio.modelo.ResultadoCierre;

public record DatosTurno(LocalDate fecha, Estado estado, BigDecimal totalVendido,
        BigDecimal efectivoDeclarado, BigDecimal diferencia, ResultadoCierre resultado) {

    public enum Estado {
        ABIERTO,
        CERRADO
    }

    public static DatosTurno abierto(LocalDate fecha) {
        return new DatosTurno(fecha, Estado.ABIERTO, null, null, null, null);
    }

    public static DatosTurno cerrado(CierreTurno cierre) {
        return new DatosTurno(cierre.getFecha(), Estado.CERRADO, cierre.getTotalVendido(),
                cierre.getEfectivoDeclarado(), cierre.diferencia(), cierre.resultado());
    }
}
