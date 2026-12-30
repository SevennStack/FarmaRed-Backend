package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.dominio.excepcion.DatoInvalidoException;

class CierreTurnoTest {

    private final Sucursal sucursal = new Sucursal("Centro", "Zona 1");
    private final Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);

    @Test
    void cajaCuadradaYFaltantesYsobrantes_seClasificanConPrecisionDecimal() {
        CierreTurno cuadrada = cierre("1000.00", "1000.00");
        assertEquals(new BigDecimal("0.00"), cuadrada.diferencia());
        assertTrue(cuadrada.estaCuadrada());

        CierreTurno faltante = cierre("950.00", "1000.00");
        assertEquals(new BigDecimal("-50.00"), faltante.diferencia());
        assertTrue(faltante.tieneFaltante());

        CierreTurno sobrante = cierre("1050.00", "1000.00");
        assertEquals(new BigDecimal("50.00"), sobrante.diferencia());
        assertTrue(sobrante.tieneSobrante());
        assertFalse(sobrante.estaCuadrada());
    }

    @Test
    void permiteCeroCentavosYMaximoExacto() {
        CierreTurno sinVentas = cierre("0", "0");
        assertEquals(ResultadoCierre.CUADRADA, sinVentas.resultado());
        assertEquals(LocalDate.of(2026, 12, 28), sinVentas.getFecha());
        assertEquals(BigDecimal.ZERO, sinVentas.getEfectivoDeclarado());
        assertEquals(BigDecimal.ZERO, sinVentas.getTotalVendido());
        assertEquals(cajero, sinVentas.getCajero());
        assertEquals(sucursal, sinVentas.getSucursal());
        assertEquals(null, sinVentas.getId());
        assertEquals(new BigDecimal("0.01"), cierre("1.01", "1.00").diferencia());
        assertEquals(new BigDecimal("99999999.99"), cierre("99999999.99", "0.00").getEfectivoDeclarado());
    }

    @Test
    void rechazaMontosNulosNegativosConEscalaExcesivaOFueraDeRango() {
        assertThrows(DatoInvalidoException.class, () -> new CierreTurno(LocalDate.now(), null,
                BigDecimal.ZERO, cajero, sucursal));
        assertThrows(DatoInvalidoException.class, () -> cierre("-0.01", "0.00"));
        assertThrows(DatoInvalidoException.class, () -> cierre("1.001", "0.00"));
        assertThrows(DatoInvalidoException.class, () -> cierre("100000000.00", "0.00"));
        assertThrows(DatoInvalidoException.class, () -> cierre("0.00", "-0.01"));
        assertThrows(DatoInvalidoException.class, () -> cierre("0.00", "1.001"));
        assertThrows(DatoInvalidoException.class, () -> cierre("0.00", "100000000.00"));
        assertThrows(DatoInvalidoException.class,
                () -> new CierreTurno(null, BigDecimal.ZERO, BigDecimal.ZERO, cajero, sucursal));
        assertThrows(DatoInvalidoException.class,
                () -> new CierreTurno(LocalDate.now(), BigDecimal.ZERO, BigDecimal.ZERO, null, sucursal));
    }

    private CierreTurno cierre(String efectivo, String total) {
        ReflectionTestUtils.setField(cajero, "id", 1L);
        ReflectionTestUtils.setField(sucursal, "id", 1L);
        return new CierreTurno(LocalDate.of(2026, 12, 28), new BigDecimal(efectivo), new BigDecimal(total),
                cajero, sucursal);
    }
}
