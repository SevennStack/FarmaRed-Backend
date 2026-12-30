package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistroSucursal(
        @NotBlank(message = "Escribe el nombre.")
        @Size(max = 80, message = "Usa 80 caracteres o menos.") String nombre,
        @NotBlank(message = "Escribe la dirección.")
        @Size(max = 200, message = "Usa 200 caracteres o menos.") String direccion) {
}
