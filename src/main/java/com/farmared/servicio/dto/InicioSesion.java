package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;

public record InicioSesion(
        @NotBlank(message = "Escribe tu usuario.") String nombreUsuario,
        @NotBlank(message = "Escribe tu contraseña.") String contrasena) {
}
