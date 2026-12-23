package com.farmared.servicio.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos para registrar o modificar un producto. Las reglas del precio y la existencia están en el dominio. */
public record SolicitudProducto(
        @NotBlank(message = "Escribe el código.")
        @Size(max = 30, message = "Usa 30 caracteres o menos.") String codigo,
        @NotBlank(message = "Escribe el nombre.")
        @Size(max = 120, message = "Usa 120 caracteres o menos.") String nombre,
        @NotBlank(message = "Escribe la presentación.")
        @Size(max = 80, message = "Usa 80 caracteres o menos.") String presentacion,
        @NotNull(message = "Escribe el precio.")
        @Digits(integer = 8, fraction = 2, message = "Usa hasta 8 enteros y 2 decimales.") BigDecimal precio,
        @NotBlank(message = "Escribe la categoría.")
        @Size(max = 60, message = "Usa 60 caracteres o menos.") String categoria,
        @NotNull(message = "Indica si requiere receta.") Boolean requiereReceta,
        @NotNull(message = "Escribe la existencia mínima.") Integer existenciaMinima) {
}
