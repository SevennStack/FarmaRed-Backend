package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;

class AnulacionTest {

    @Test
    void registraLaVentaMotivoFechaYGerenteSinDuplicarDatosDeVenta() {
        Sucursal sucursal = Datos.sucursal(1, "Centro");
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 10L);
        Venta venta = new Venta(cajero, LocalDateTime.of(2026, 12, 25, 10, 0));
        ReflectionTestUtils.setField(venta, "id", 20L);
        LocalDateTime fecha = LocalDateTime.of(2026, 12, 25, 11, 0);

        Anulacion anulacion = new Anulacion(venta, "  Error de captura  ", fecha, gerente);
        ReflectionTestUtils.setField(anulacion, "ventaId", venta.getId());

        assertEquals(20L, anulacion.getVentaId());
        assertEquals(venta, anulacion.getVenta());
        assertEquals("Error de captura", anulacion.getMotivo());
        assertEquals(fecha, anulacion.getFechaHora());
        assertEquals(gerente, anulacion.getGerente());
        assertEquals(Venta.Estado.REGISTRADA, venta.getEstado());
    }

    @Test
    void rechazaDatosObligatoriosYMotivoMayorQueLaColumna() {
        Sucursal sucursal = Datos.sucursal(1, "Centro");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        Venta venta = new Venta(new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal), LocalDateTime.now());

        assertThrows(DatoInvalidoException.class,
                () -> new Anulacion(null, "Motivo", LocalDateTime.now(), gerente));
        assertThrows(DatoInvalidoException.class,
                () -> new Anulacion(venta, " ", LocalDateTime.now(), gerente));
        assertThrows(DatoInvalidoException.class,
                () -> new Anulacion(venta, "x".repeat(251), LocalDateTime.now(), gerente));
        assertThrows(DatoInvalidoException.class,
                () -> new Anulacion(venta, "Motivo", null, gerente));
        assertThrows(DatoInvalidoException.class,
                () -> new Anulacion(venta, "Motivo", LocalDateTime.now(), null));
    }
}
