package com.farmared.servicio.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.Datos;
import com.farmared.dominio.modelo.Anulacion;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta;

class DatosVentaTest {

    @Test
    void incluyeDatosMinimosYAnulacionSoloCuandoExiste() {
        Sucursal sucursal = Datos.sucursal(1, "Centro");
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Venta venta = new Venta(cajero, LocalDateTime.of(2026, 12, 25, 10, 0));
        ReflectionTestUtils.setField(venta, "id", 20L);
        ReflectionTestUtils.setField(venta, "total", new BigDecimal("30.00"));
        assertNull(new DatosVenta(venta).anulacion());

        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 10L);
        Anulacion anulacion = new Anulacion(venta, "Motivo", LocalDateTime.of(2026, 12, 25, 11, 0), gerente);
        ReflectionTestUtils.setField(venta, "anulacion", anulacion);
        venta.anular();

        DatosVenta datos = new DatosVenta(venta);
        assertEquals(20L, datos.id());
        assertEquals("Cajero", datos.cajero());
        assertEquals(new BigDecimal("30.00"), datos.total());
        assertEquals(Venta.Estado.ANULADA, datos.estado());
        assertEquals("Motivo", datos.anulacion().motivo());
        assertEquals("Gerente", datos.anulacion().gerente());
    }
}
