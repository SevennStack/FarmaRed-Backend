package com.farmared.servicio.dto;

/** Producto ordenado por cantidad vendida en un rango de fechas. */
public record DatosProductoMasVendido(Long productoId, String producto, long cantidadVendida) {
}
