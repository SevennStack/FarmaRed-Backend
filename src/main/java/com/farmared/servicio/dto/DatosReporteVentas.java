package com.farmared.servicio.dto;

import java.math.BigDecimal;

/** Resumen de ventas registradas de una sucursal en un rango de fechas. */
public record DatosReporteVentas(Long sucursalId, String sucursal, long cantidadVentas, BigDecimal total) {
}
