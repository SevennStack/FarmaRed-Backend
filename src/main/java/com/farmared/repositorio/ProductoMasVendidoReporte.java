package com.farmared.repositorio;

/** Cantidad vendida de un producto en un rango de fechas. */
public record ProductoMasVendidoReporte(Long productoId, String producto, Long cantidadVendida) {
}
