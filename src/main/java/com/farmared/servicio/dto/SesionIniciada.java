package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.Rol;

/** @param sucursal nombre de su sucursal; vacío para el administrador general */
public record SesionIniciada(String token, String nombreCompleto, Rol rol, String sucursal) {
}
