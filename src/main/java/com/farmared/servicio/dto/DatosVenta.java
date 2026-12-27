package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.farmared.dominio.modelo.Venta;
import com.farmared.dominio.modelo.Venta.Estado;

public record DatosVenta(Long id, LocalDateTime fechaHora, String cajero, BigDecimal total, Estado estado,
        AnulacionRegistrada anulacion) {

    public DatosVenta(Venta venta) {
        this(venta.getId(), venta.getFechaHora(), venta.getCajero().getNombreCompleto(), venta.getTotal(),
                venta.getEstado(), venta.getAnulacion() == null ? null : new AnulacionRegistrada(venta.getAnulacion()));
    }
}
