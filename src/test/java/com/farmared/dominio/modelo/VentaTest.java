package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.VentaYaAnuladaException;

class VentaTest {

    @Test
    void anularCambiaEstadoUnaVezYConservaImportesDetallesYSalidas() {
        Sucursal sucursal = Datos.sucursal(1, "Centro");
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Producto producto = new Producto("P-1", "Producto", "Unidad", new BigDecimal("20.00"), "Prueba", false, 0);
        Lote lote = new Lote("L-1", 8, BigDecimal.ONE, LocalDate.now().plusDays(2), producto, sucursal,
                new Proveedor("Proveedor", "123", "5555"));
        ReflectionTestUtils.setField(lote, "id", 40L);
        Venta venta = new Venta(cajero, LocalDateTime.now());
        venta.agregar(producto, 5, List.of(lote));
        venta.aplicarDescuentoAfiliacion(new TarjetaAfiliacion("AF-1"));
        BigDecimal subtotal = venta.getSubtotal();
        BigDecimal descuento = venta.getDescuento();
        BigDecimal total = venta.getTotal();

        venta.anular();

        assertEquals(Venta.Estado.ANULADA, venta.getEstado());
        assertEquals(subtotal, venta.getSubtotal());
        assertEquals(descuento, venta.getDescuento());
        assertEquals(total, venta.getTotal());
        assertEquals(1, venta.getDetalles().size());
        assertEquals(5, venta.getDetalles().get(0).getSalidas().stream().mapToInt(DetalleVenta.SalidaLote::cantidad).sum());
        assertEquals(3, lote.getCantidad());
        assertThrows(VentaYaAnuladaException.class, venta::anular);
    }
}
