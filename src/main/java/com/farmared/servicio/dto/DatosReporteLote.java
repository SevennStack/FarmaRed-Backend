package com.farmared.servicio.dto;

import java.time.LocalDate;

import com.farmared.dominio.modelo.EstadoAlerta;
import com.farmared.dominio.modelo.Lote;

/** Lote de cualquier sucursal, para el reporte de lotes por vencer del administrador general. */
public record DatosReporteLote(Long id, Long sucursalId, String sucursal, Long productoId, String producto,
        String numero, int cantidad, LocalDate fechaVencimiento, EstadoAlerta estado) {

    public DatosReporteLote(Lote lote, LocalDate hoy) {
        this(lote.getId(), lote.getSucursal().getId(), lote.getSucursal().getNombre(), lote.getProducto().getId(),
                lote.getProducto().getNombre(), lote.getNumero(), lote.getCantidad(), lote.getFechaVencimiento(),
                lote.estadoAlerta(hoy));
    }
}
