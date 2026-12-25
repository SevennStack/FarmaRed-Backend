package com.farmared.servicio.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * No incluye el destino: es la sucursal del gerente que hace la solicitud.
 *
 * @param cantidad se recibe como decimal para rechazar 2.5; como entero, se guardaría 2 sin avisar
 */
public record SolicitudTraslado(
        @NotNull(message = "Elige la sucursal de origen.") Long origenId,
        @NotNull(message = "Elige el producto.") Long productoId,
        @NotNull(message = "Escribe la cantidad.")
        @Digits(integer = 9, fraction = 0, message = "Escribe un número entero de hasta 9 dígitos.")
        BigDecimal cantidad) {
}
