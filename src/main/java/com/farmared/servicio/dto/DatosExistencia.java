package com.farmared.servicio.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Sucursal;

/** Existencia de un producto en una sucursal y el detalle de sus lotes. */
public record DatosExistencia(Long productoId, String codigo, String producto, String presentacion,
        Long sucursalId, String sucursal, long disponibles, long vencidas, List<Detalle> lotes) {

    /** Datos de un lote, sin exponer entidades de persistencia. */
    public record Detalle(Long id, String numero, int cantidad, BigDecimal costo, String proveedor,
            LocalDate fechaVencimiento, boolean vencido) {
    }

    public static DatosExistencia de(Producto producto, Sucursal sucursal, List<Lote> lotes, LocalDate hoy) {
        List<Detalle> detalles = lotes.stream()
                .map(lote -> new Detalle(lote.getId(), lote.getNumero(), lote.getCantidad(), lote.getCosto(),
                        lote.getProveedor().getNombre(), lote.getFechaVencimiento(), lote.diasRestantes(hoy) < 0))
                .toList();
        long disponibles = detalles.stream().filter(detalle -> !detalle.vencido())
                .mapToLong(Detalle::cantidad).sum();
        long vencidas = detalles.stream().filter(Detalle::vencido).mapToLong(Detalle::cantidad).sum();
        return new DatosExistencia(producto.getId(), producto.getCodigo(), producto.getNombre(),
                producto.getPresentacion(), sucursal.getId(), sucursal.getNombre(), disponibles, vencidas, detalles);
    }
}
