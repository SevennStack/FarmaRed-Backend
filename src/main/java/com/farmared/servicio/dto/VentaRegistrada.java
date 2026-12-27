package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Importes finales confirmados por el servidor para una venta registrada. */
public record VentaRegistrada(Long id, LocalDateTime fechaHora, BigDecimal subtotal, BigDecimal descuento,
        BigDecimal total) {
}
