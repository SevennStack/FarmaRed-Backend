package com.farmared.servicio.dto;

import java.math.BigDecimal;

public record ProductoParaVenta(Long id, String codigo, String nombre, String presentacion,
        BigDecimal precio, boolean requiereReceta, Long existencia) {
}
