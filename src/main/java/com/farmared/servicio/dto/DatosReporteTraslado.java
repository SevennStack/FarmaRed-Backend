package com.farmared.servicio.dto;

import java.time.LocalDateTime;

import com.farmared.dominio.modelo.EstadoTraslado;

/** Datos de un traslado y fecha de su última actualización para el reporte. */
public record DatosReporteTraslado(Long id, Long productoId, String producto, Long origenId, String origen,
        Long destinoId, String destino, int cantidad, EstadoTraslado estado, LocalDateTime ultimaActualizacion) {
}