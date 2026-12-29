package com.farmared.servicio.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public record SolicitudCierreTurno(
        @NotNull(message = "El efectivo declarado debe ser un monto válido, mayor o igual a cero y con máximo dos decimales.")
        @DecimalMin(value = "0.00", message = "El efectivo declarado debe ser un monto válido, mayor o igual a cero y con máximo dos decimales.")
        @Digits(integer = 8, fraction = 2,
                message = "El efectivo declarado debe ser un monto válido, mayor o igual a cero y con máximo dos decimales.")
        BigDecimal efectivoDeclarado) {
}
