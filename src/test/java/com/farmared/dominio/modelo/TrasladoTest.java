package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;

class TrasladoTest {

    private final Sucursal centro = Datos.sucursal(1, "Centro");
    private final Sucursal norte = Datos.sucursal(2, "Norte");
    private final Producto producto = new Producto("MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("48.00"),
            "Antibióticos", true, 10);

    @Test
    void trasladoNuevo_quedaSolicitado() {
        // Dadas dos sucursales distintas, cuando se crea el traslado de una unidad
        Traslado traslado = new Traslado(1, producto, norte, centro);

        // Entonces queda solicitado y sin motivo de rechazo
        assertEquals(EstadoTraslado.SOLICITADO, traslado.getEstado());
        assertNull(traslado.getMotivoRechazo());
    }

    // HU-22 C3
    @Test
    void crearTrasladoConMismaSucursal_lanzaExcepcion() {
        // Dada la sucursal Centro como destino, cuando también se elige como origen
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> new Traslado(20, producto, Datos.sucursal(1, "Centro"), centro));

        // Entonces se rechaza e indica el motivo
        assertEquals("origenId", error.getCampo());
        assertEquals("El origen y el destino deben ser distintos.", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -20})
    void crearTrasladoConCantidadCeroONegativa_lanzaExcepcion(int cantidad) {
        // Dada una cantidad de cero o negativa, cuando se crea el traslado
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> new Traslado(cantidad, producto, norte, centro));

        // Entonces se rechaza e indica el campo y el motivo
        assertEquals("cantidad", error.getCampo());
        assertEquals("La cantidad debe ser mayor que cero.", error.getMessage());
    }
}
