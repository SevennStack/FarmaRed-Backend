package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ConfirmacionVenta(
        @NotEmpty(message = "Agrega al menos un producto al carrito.")
        List<@NotNull(message = "Falta una línea de la venta.") @Valid Linea> lineas) {

    public record Linea(
            @NotNull(message = "Elige el producto.") @Positive(message = "El producto no es válido.") Long productoId,
            @NotNull(message = "Escribe la cantidad.")
            @Positive(message = "La cantidad debe ser mayor que cero.")
            @Digits(integer = 10, fraction = 0, message = "La cantidad debe ser un número entero.")
            @DecimalMax(value = "2147483647", message = "La cantidad supera el máximo permitido.") BigDecimal cantidad) {
    }
}
