package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;

public record SolicitudAnulacion(
        @NotBlank(message = "Escribe el motivo de la anulación.") String motivo) {
}
