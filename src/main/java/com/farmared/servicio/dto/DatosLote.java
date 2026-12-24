package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.farmared.dominio.modelo.Lote;

public record DatosLote(Long id, Long productoId, String producto, String numero, int cantidad, BigDecimal costo,
        LocalDate fechaVencimiento, Long proveedorId, String proveedor, Long sucursalId, int existencia) {

    public DatosLote(Lote lote, int existencia) {
        this(lote.getId(), lote.getProducto().getId(), lote.getProducto().getNombre(), lote.getNumero(),
                lote.getCantidad(), lote.getCosto(), lote.getFechaVencimiento(), lote.getProveedor().getId(),
                lote.getProveedor().getNombre(), lote.getSucursal().getId(), existencia);
    }
}
