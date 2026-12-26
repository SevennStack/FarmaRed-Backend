package com.farmared.repositorio;

import java.time.LocalDateTime;

import com.farmared.dominio.modelo.EstadoTraslado;

/** Proyección de datos persistidos para consultar el reporte de traslados. */
public record TrasladoReporte(Long id, Long productoId, String producto, Long origenId, String origen,
        Long destinoId, String destino, int cantidad, EstadoTraslado estado, LocalDateTime ultimaActualizacion) {
}