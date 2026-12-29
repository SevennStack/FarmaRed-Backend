package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.EstadoTrasladoInvalidoException;
import com.farmared.dominio.modelo.Traslado.LoteMovido;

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

    // HU-23 C4
    @Test
    void aprobarORechazarTrasladoEnviado_lanzaExcepcion() {
        // Dado un traslado enviado
        Traslado traslado = trasladoEn(EstadoTraslado.ENVIADO);

        // Cuando se intenta aprobar o rechazar
        EstadoTrasladoInvalidoException alAprobar = assertThrows(EstadoTrasladoInvalidoException.class,
                traslado::aprobar);
        EstadoTrasladoInvalidoException alRechazar = assertThrows(EstadoTrasladoInvalidoException.class,
                () -> traslado.rechazar("No hay suficiente"));

        // Entonces se indica que solo se puede con uno solicitado, y sigue enviado
        String mensaje = "Solo se puede aprobar o rechazar un traslado solicitado. Este traslado está enviado.";
        assertEquals(mensaje, alAprobar.getMessage());
        assertEquals(mensaje, alRechazar.getMessage());
        assertEquals(EstadoTraslado.ENVIADO, traslado.getEstado());
        assertNull(traslado.getMotivoRechazo());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTraslado.class, names = {"APROBADO", "RECIBIDO", "RECHAZADO"})
    void aprobarORechazarOtroEstado_lanzaExcepcion(EstadoTraslado estado) {
        // Dado un traslado que ya no está solicitado, cuando se aprueba o rechaza, entonces no cambia
        Traslado traslado = trasladoEn(estado);

        assertThrows(EstadoTrasladoInvalidoException.class, traslado::aprobar);
        assertThrows(EstadoTrasladoInvalidoException.class, () -> traslado.rechazar("No hay suficiente"));
        assertEquals(estado, traslado.getEstado());
    }

    // HU-24 C1
    @Test
    void enviarTrasladoAprobado_pasaAEnviado() {
        // Dado un traslado aprobado
        Traslado traslado = trasladoEn(EstadoTraslado.APROBADO);

        // Cuando se marca como enviado
        traslado.enviar();

        // Entonces pasa a enviado
        assertEquals(EstadoTraslado.ENVIADO, traslado.getEstado());
    }

    // HU-24 C2
    @Test
    void enviarTrasladoSolicitado_lanzaExcepcion() {
        // Dado un traslado solicitado, cuando se intenta enviar
        EstadoTrasladoInvalidoException error = assertThrows(EstadoTrasladoInvalidoException.class,
                () -> new Traslado(20, producto, norte, centro).enviar());

        // Entonces indica que primero debe aprobarse
        assertEquals("Solo se puede enviar un traslado aprobado. Este traslado está solicitado.", error.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void rechazarSinMotivo_lanzaExcepcionYSigueSolicitado(String motivo) {
        // Dado un traslado solicitado
        Traslado traslado = new Traslado(20, producto, norte, centro);

        // Cuando se rechaza sin motivo
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class, () -> traslado.rechazar(motivo));

        // Entonces indica el campo y sigue solicitado
        assertEquals("motivo", error.getCampo());
        assertEquals(EstadoTraslado.SOLICITADO, traslado.getEstado());
    }

    // HU-25 C3
    @Test
    void recibirTrasladoAprobado_lanzaExcepcion() {
        // Dado un traslado aprobado, pero no enviado
        Traslado traslado = trasladoEn(EstadoTraslado.APROBADO);

        // Cuando se intenta recibir
        EstadoTrasladoInvalidoException error = assertThrows(EstadoTrasladoInvalidoException.class,
                () -> traslado.recibir(Set.of(new LoteMovido(1L, 2L, 20))));

        // Entonces indica que aún no ha sido enviado, y sigue aprobado
        assertEquals("El traslado aún no ha sido enviado. Este traslado está aprobado.", error.getMessage());
        assertEquals(EstadoTraslado.APROBADO, traslado.getEstado());
        assertEquals(Set.of(), traslado.getLotesMovidos());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTraslado.class, names = {"SOLICITADO", "RECIBIDO", "RECHAZADO"})
    void recibirOtroEstado_lanzaExcepcion(EstadoTraslado estado) {
        // Dado un traslado que no está enviado, cuando se recibe, entonces no cambia
        Traslado traslado = trasladoEn(estado);

        assertThrows(EstadoTrasladoInvalidoException.class,
                () -> traslado.recibir(Set.of(new LoteMovido(1L, 2L, 20))));
        assertEquals(estado, traslado.getEstado());
    }

    @Test
    void recibirConLotesQueNoSumanLaCantidad_lanzaExcepcion() {
        // Dado un traslado enviado de 20 unidades, cuando los lotes movidos suman 19
        Traslado traslado = trasladoEn(EstadoTraslado.ENVIADO);

        assertThrows(DatoInvalidoException.class, () -> traslado.recibir(Set.of(new LoteMovido(1L, 2L, 19))));

        // Entonces sigue enviado
        assertEquals(EstadoTraslado.ENVIADO, traslado.getEstado());
    }

    /** Todavía no hay una operación para llegar a todos los estados. */
    private Traslado trasladoEn(EstadoTraslado estado) {
        Traslado traslado = new Traslado(20, producto, norte, centro);
        ReflectionTestUtils.setField(traslado, "estado", estado);
        return traslado;
    }
}
