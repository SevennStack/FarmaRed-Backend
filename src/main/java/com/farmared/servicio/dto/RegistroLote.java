package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegistroLote(
        @NotNull(message = "Elige el producto.") Long productoId,
        @NotBlank(message = "Escribe el número de lote.")
        @Size(max = 40, message = "Usa 40 caracteres o menos.") String numero,
        @NotNull(message = "Escribe la cantidad.") Integer cantidad,
        @NotNull(message = "Escribe el costo.")
        @Digits(integer = 8, fraction = 2, message = "Usa hasta 8 enteros y 2 decimales.") BigDecimal costo,
        @NotNull(message = "Escribe la fecha de vencimiento.") LocalDate fechaVencimiento,
        @NotNull(message = "Elige el proveedor.") Long proveedorId) {
}
