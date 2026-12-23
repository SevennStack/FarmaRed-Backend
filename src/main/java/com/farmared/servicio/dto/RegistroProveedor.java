package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistroProveedor(
        @NotBlank(message = "Escribe el nombre.")
        @Size(max = 120, message = "Usa 120 caracteres o menos.") String nombre,
        @NotBlank(message = "Escribe el NIT.")
        @Size(max = 15, message = "Usa 15 caracteres o menos.") String nit,
        @NotBlank(message = "Escribe el teléfono.")
        @Size(max = 20, message = "Usa 20 caracteres o menos.") String telefono) {
}
