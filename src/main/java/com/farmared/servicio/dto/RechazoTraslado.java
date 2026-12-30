package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RechazoTraslado(
        @NotBlank(message = "Escribe el motivo del rechazo.")
        @Size(max = 250, message = "Usa 250 caracteres o menos.") String motivo) {
}
