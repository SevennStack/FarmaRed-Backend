package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.farmared.dominio.excepcion.DatoInvalidoException;

class TarjetaAfiliacionTest {

    @Test
    void tarjetaNueva_normalizaNumeroYQuedaActiva() {
        TarjetaAfiliacion tarjeta = new TarjetaAfiliacion("  AF-123  ");

        assertEquals("AF-123", tarjeta.getNumeroTarjeta());
        assertTrue(tarjeta.isActiva());
    }

    @Test
    void desactivarConservaElNumeroYMarcaLaTarjetaInactiva() {
        TarjetaAfiliacion tarjeta = new TarjetaAfiliacion("AF-123");

        tarjeta.desactivar();

        assertEquals("AF-123", tarjeta.getNumeroTarjeta());
        assertFalse(tarjeta.isActiva());
    }

    @Test
    void numeroVacioOExcesivo_seRechaza() {
        assertThrows(DatoInvalidoException.class, () -> new TarjetaAfiliacion("   "));
        assertThrows(DatoInvalidoException.class, () -> new TarjetaAfiliacion("A".repeat(31)));
    }
}