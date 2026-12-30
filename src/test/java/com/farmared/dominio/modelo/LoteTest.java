package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;

class LoteTest {

    private static final LocalDate HOY = LocalDate.of(2026, 1, 10);

    // HU-14 C1 y C3
    @ParameterizedTest
    @CsvSource({
            "2025-12-31, -10, VENCIDO",
            "2026-01-09, -1, VENCIDO",
            "2026-01-10, 0, POR_VENCER",
            "2026-01-11, 1, POR_VENCER",
            "2026-02-09, 30, POR_VENCER"})
    void lote_indicaSusDiasRestantesYSiEstaVencido(LocalDate vencimiento, long dias, EstadoAlerta estado) {
        // Dado un lote con esa fecha de vencimiento
        Lote lote = new Lote("L-100", 20, new BigDecimal("2.50"), vencimiento,
                new Producto("MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("48.00"), "Antibióticos", true, 10),
                Datos.sucursal(1, "Centro"), new Proveedor("Distribuidora", "123-4", "5555-0101"));

        // Cuando se revisa hoy, entonces indica los días que faltan y su estado (SUP-5)
        assertEquals(dias, lote.diasRestantes(HOY));
        assertEquals(estado, lote.estadoAlerta(HOY));
    }

    @org.junit.jupiter.api.Test
    void restaurarPermiteLoteEnCeroAunqueEsteVencido() {
        Lote lote = crearLote(0);

        lote.restaurar(5);

        assertEquals(5, lote.getCantidad());
        assertEquals(EstadoAlerta.VENCIDO, lote.estadoAlerta(HOY));
    }

    @org.junit.jupiter.api.Test
    void restaurarRechazaCantidadNoPositivaYDesbordamiento() {
        Lote lote = crearLote(3);

        assertThrows(DatoInvalidoException.class, () -> lote.restaurar(0));
        assertThrows(DatoInvalidoException.class, () -> lote.restaurar(-1));
        Lote lleno = crearLote(Integer.MAX_VALUE);
        assertThrows(DatoInvalidoException.class, () -> lleno.restaurar(1));
        assertEquals(3, lote.getCantidad());
    }

    @org.junit.jupiter.api.Test
    void recibirRechazaCantidadNoPositivaYDesbordamiento() {
        Lote lote = crearLote(3);
        lote.recibir(4);
        assertEquals(7, lote.getCantidad());

        assertThrows(DatoInvalidoException.class, () -> lote.recibir(0));
        Lote lleno = crearLote(Integer.MAX_VALUE);
        assertThrows(DatoInvalidoException.class, () -> lleno.recibir(1));
        assertEquals(7, lote.getCantidad());
    }

    private static Lote crearLote(int cantidad) {
        Lote lote = new Lote("L-100", 1, new BigDecimal("2.50"), HOY.minusDays(1),
                new Producto("MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("48.00"), "Antibióticos", true, 10),
                Datos.sucursal(1, "Centro"), new Proveedor("Distribuidora", "123-4", "5555-0101"));
        org.springframework.test.util.ReflectionTestUtils.setField(lote, "cantidad", cantidad);
        return lote;
    }
}
