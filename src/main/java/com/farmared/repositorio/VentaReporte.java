package com.farmared.repositorio;

import java.math.BigDecimal;

/** Totales de ventas registradas agrupados por sucursal. */
public record VentaReporte(Long sucursalId, String sucursal, Long cantidadVentas, BigDecimal total) {
}
