package com.farmared.servicio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.farmared.dominio.modelo.Rol;

/**
 * @param contrasena vacía para conservar la actual
 * @param sucursalId vacío solo para el administrador general
 */
public record ModificacionUsuario(
        @NotBlank(message = "Escribe el nombre completo.")
        @Size(max = 120, message = "Usa 120 caracteres o menos.") String nombreCompleto,
        @NotBlank(message = "Escribe el nombre de usuario.")
        @Size(max = 50, message = "Usa 50 caracteres o menos.") String nombreUsuario,
        String contrasena,
        @NotNull(message = "Elige un rol.") Rol rol,
        Long sucursalId) {
}
