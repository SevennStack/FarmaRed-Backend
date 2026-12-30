package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Datos para confirmar una venta, su receta opcional y la afiliación del cliente. */
public record ConfirmacionVenta(
        @NotEmpty(message = "Agrega al menos un producto al carrito.")
        List<@NotNull(message = "Falta una línea de la venta.") @Valid Linea> lineas,
        @Size(max = 20, message = "El número de colegiado no puede superar 20 caracteres.") String numeroColegiado,
        @Size(max = 120, message = "El nombre del paciente no puede superar 120 caracteres.") String nombrePaciente,
        Boolean clienteAfiliado,
        @Size(max = 30, message = "El número de tarjeta no puede superar 30 caracteres.") String numeroTarjeta,
        Boolean registrarTarjetaNueva) {

    public ConfirmacionVenta {
        registrarTarjetaNueva = Boolean.TRUE.equals(registrarTarjetaNueva);
    }

    public ConfirmacionVenta(List<Linea> lineas, String numeroColegiado, String nombrePaciente) {
        this(lineas, numeroColegiado, nombrePaciente, false, null, false);
    }

    public ConfirmacionVenta(List<Linea> lineas, String numeroColegiado, String nombrePaciente,
            Boolean clienteAfiliado, String numeroTarjeta) {
        this(lineas, numeroColegiado, nombrePaciente, clienteAfiliado, numeroTarjeta, false);
    }

    public record Linea(
            @NotNull(message = "Elige el producto.") @Positive(message = "El producto no es válido.") Long productoId,
            @NotNull(message = "Escribe la cantidad.")
            @Positive(message = "La cantidad debe ser mayor que cero.")
            @Digits(integer = 10, fraction = 0, message = "La cantidad debe ser un número entero.")
            @DecimalMax(value = "2147483647", message = "La cantidad supera el máximo permitido.") BigDecimal cantidad) {
    }
}
