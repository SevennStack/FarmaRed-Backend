package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.farmared.Datos;

class SesionTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 1, 5, 8, 0);

    private final Usuario cajero = Datos.usuario(1, "jperez", Rol.CAJERO, Datos.sucursal(1, "Centro"));
    private final Sesion sesion = new Sesion(cajero, INICIO, INICIO.plusHours(8));

    @Test
    void sesionNueva_tieneIdentificadorPropioYQuedaAbierta() {
        // Dado un cajero, cuando se crea su sesión, entonces tiene su propio id y queda abierta
        assertNotEquals(sesion.getId(), new Sesion(cajero, INICIO, INICIO.plusHours(8)).getId());
        assertSame(cajero, sesion.getUsuario());
        assertEquals(INICIO, sesion.getFechaInicio());
        assertEquals(INICIO.plusHours(8), sesion.getFechaVencimiento());
        assertNull(sesion.getFechaCierre());
    }

    @Test
    void sesionAbierta_estaActivaHastaSuVencimiento() {
        // Dada una sesión de 8 horas, cuando se consulta a distintas horas, entonces está activa hasta que vence
        assertTrue(sesion.estaActiva(INICIO));
        assertTrue(sesion.estaActiva(INICIO.plusHours(8).minusSeconds(1)));
        assertFalse(sesion.estaActiva(INICIO.plusHours(8)));
    }

    @Test
    void sesionCerrada_yaNoEstaActiva() {
        // Dada una sesión abierta, cuando se cierra
        sesion.cerrar(INICIO.plusHours(1));

        // Entonces ya no está activa
        assertFalse(sesion.estaActiva(INICIO.plusHours(1)));
    }

    @Test
    void cerrarDosVeces_conservaElPrimerCierre() {
        // Dada una sesión cerrada
        sesion.cerrar(INICIO.plusHours(1));

        // Cuando se vuelve a cerrar
        sesion.cerrar(INICIO.plusHours(2));

        // Entonces conserva la hora del primer cierre
        assertEquals(INICIO.plusHours(1), sesion.getFechaCierre());
    }
}
