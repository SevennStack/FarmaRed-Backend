package com.farmared.servicio.dto;

import java.time.LocalDate;

import com.farmared.dominio.modelo.EstadoAlerta;
import com.farmared.dominio.modelo.Lote;

/** @param diasRestantes cero si vence hoy; negativo si ya venció */
public record DatosAlertaLote(Long id, Long productoId, String producto, String numero, int cantidad,
        LocalDate fechaVencimiento, long diasRestantes, EstadoAlerta estado) {

    public DatosAlertaLote(Lote lote, LocalDate hoy) {
        this(lote.getId(), lote.getProducto().getId(), lote.getProducto().getNombre(), lote.getNumero(),
                lote.getCantidad(), lote.getFechaVencimiento(), lote.diasRestantes(hoy), lote.estadoAlerta(hoy));
    }
}
