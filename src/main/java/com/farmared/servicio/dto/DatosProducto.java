package com.farmared.servicio.dto;

import java.math.BigDecimal;

import com.farmared.dominio.modelo.Producto;

public record DatosProducto(Long id, String codigo, String nombre, String presentacion, BigDecimal precio,
        String categoria, boolean requiereReceta, int existenciaMinima, boolean activo) {

    public DatosProducto(Producto producto) {
        this(producto.getId(), producto.getCodigo(), producto.getNombre(), producto.getPresentacion(),
                producto.getPrecio(), producto.getCategoria(), producto.isRequiereReceta(),
                producto.getExistenciaMinima(), producto.isActivo());
    }
}
