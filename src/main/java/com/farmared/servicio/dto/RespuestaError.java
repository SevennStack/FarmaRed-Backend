package com.farmared.servicio.dto;

import java.util.Map;

/**
 * Única forma en que la API responde un error.
 *
 * @param campos mensaje de cada campo no válido; vacío si el error no es de un campo
 */
public record RespuestaError(String codigo, String mensaje, Map<String, String> campos) {

    public RespuestaError(String codigo, String mensaje) {
        this(codigo, mensaje, Map.of());
    }
}
