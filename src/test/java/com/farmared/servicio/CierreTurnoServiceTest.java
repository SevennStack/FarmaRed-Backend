package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.dominio.excepcion.CierreTurnoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TotalVendidoFueraDeRangoException;
import com.farmared.dominio.modelo.CierreTurno;
import com.farmared.dominio.modelo.ResultadoCierre;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.repositorio.CierreTurnoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.DatosTurno;
import com.farmared.servicio.dto.SolicitudCierreTurno;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class CierreTurnoServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 28);
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-28T18:30:00Z"),
            ZoneId.of("America/Guatemala"));
    private static final UsuarioActual CAJERO_ACTUAL =
            new UsuarioActual(8L, "cajero", Rol.CAJERO, 3L, UUID.randomUUID());

    @Mock private CierreTurnoRepository cierres;
    @Mock private UsuarioRepository usuarios;
    @Mock private VentaRepository ventas;

    private Sucursal sucursal;
    private Usuario cajero;
    private CierreTurnoService servicio;

    @BeforeEach
    void preparar() {
        sucursal = new Sucursal("Centro", "Zona 1");
        cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        ReflectionTestUtils.setField(sucursal, "id", 3L);
        ReflectionTestUtils.setField(cajero, "id", 8L);
        servicio = new CierreTurnoService(cierres, usuarios, ventas, RELOJ);
    }

    @Test
    void consultarTurnoAbiertoNoExponeTotalVendido() {
        when(usuarios.findById(8L)).thenReturn(Optional.of(cajero));

        DatosTurno resultado = servicio.consultar(CAJERO_ACTUAL);

        assertEquals(DatosTurno.Estado.ABIERTO, resultado.estado());
        assertEquals(HOY, resultado.fecha());
        assertEquals(null, resultado.totalVendido());
        verify(cierres).findByCajero_IdAndFecha(8L, HOY);
        verifyNoInteractions(ventas);
    }

    @Test
    void consultarTurnoCerradoDevuelveLosImportesPersistidos() {
        when(usuarios.findById(8L)).thenReturn(Optional.of(cajero));
        CierreTurno cierre = new CierreTurno(HOY, new BigDecimal("950.00"), new BigDecimal("1000.00"),
                cajero, sucursal);
        when(cierres.findByCajero_IdAndFecha(8L, HOY)).thenReturn(Optional.of(cierre));

        DatosTurno resultado = servicio.consultar(CAJERO_ACTUAL);

        assertEquals(DatosTurno.Estado.CERRADO, resultado.estado());
        assertEquals(new BigDecimal("1000.00"), resultado.totalVendido());
        assertEquals(new BigDecimal("-50.00"), resultado.diferencia());
        assertEquals(ResultadoCierre.FALTANTE, resultado.resultado());
    }

    @Test
    void fechaDelTurnoUsaLaZonaDelClockAlCruzarMedianoche() {
        when(usuarios.findById(8L)).thenReturn(Optional.of(cajero));
        CierreTurnoService antesDeMedianoche = new CierreTurnoService(cierres, usuarios, ventas,
                Clock.fixed(Instant.parse("2026-12-29T05:59:59Z"), ZoneId.of("America/Guatemala")));
        CierreTurnoService despuesDeMedianoche = new CierreTurnoService(cierres, usuarios, ventas,
                Clock.fixed(Instant.parse("2026-12-29T06:00:01Z"), ZoneId.of("America/Guatemala")));

        assertEquals(LocalDate.of(2026, 12, 28), antesDeMedianoche.consultar(CAJERO_ACTUAL).fecha());
        assertEquals(LocalDate.of(2026, 12, 29), despuesDeMedianoche.consultar(CAJERO_ACTUAL).fecha());
    }

    @Test
    void cerrarTomaBloqueoCalculaSoloDiaActualYGuardaResultado() {
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        when(cierres.existsByCajero_IdAndFecha(8L, HOY)).thenReturn(false);
        when(ventas.totalVendidoDelDia(8L, 3L, HOY.atStartOfDay(), HOY.plusDays(1).atStartOfDay(), Estado.REGISTRADA))
                .thenReturn(new BigDecimal("1000.00"));
        when(cierres.saveAndFlush(any(CierreTurno.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        DatosTurno resultado = servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(new BigDecimal("950.00")));

        assertEquals(HOY, resultado.fecha());
        assertEquals(new BigDecimal("-50.00"), resultado.diferencia());
        assertEquals(ResultadoCierre.FALTANTE, resultado.resultado());
        verify(usuarios).buscarParaOperacionDeCaja(8L);
        verify(cierres).saveAndFlush(any(CierreTurno.class));
    }

    @Test
    void cerrarConCeroVentasPermiteDeclararCero() {
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        when(cierres.existsByCajero_IdAndFecha(8L, HOY)).thenReturn(false);
        when(ventas.totalVendidoDelDia(any(), any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(cierres.saveAndFlush(any(CierreTurno.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        DatosTurno resultado = servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO));

        assertEquals(ResultadoCierre.CUADRADA, resultado.resultado());
        assertEquals(new BigDecimal("0"), resultado.totalVendido());
    }

    @Test
    void cierreDuplicadoNoCalculaVentasNiPersiste() {
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        when(cierres.existsByCajero_IdAndFecha(8L, HOY)).thenReturn(true);

        var error = assertThrows(CierreTurnoDuplicadoException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO)));

        assertEquals("Ya existe un cierre para esta fecha.", error.getMessage());
        verifyNoInteractions(ventas);
        verify(cierres, never()).saveAndFlush(any());
    }

    @Test
    void rechazaEfectivoInvalidoAntesDeAdquirirBloqueo() {
        assertThrows(DatoInvalidoException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(new BigDecimal("-1.00"))));
        assertThrows(DatoInvalidoException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(new BigDecimal("1.001"))));
        assertThrows(DatoInvalidoException.class, () -> servicio.cerrar(CAJERO_ACTUAL, null));
        verifyNoInteractions(usuarios, cierres, ventas);
    }

    @Test
    void rechazaUsuarioInactivoRolIncorrectoOSucursalInconsistente() {
        cajero.desactivar();
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO)));

        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        when(usuarios.findById(8L)).thenReturn(Optional.of(gerente));
        assertThrows(OperacionNoPermitidaException.class, () -> servicio.consultar(CAJERO_ACTUAL));
    }

    @Test
    void rechazaSumaDiariaQueNoCabeEnDecimalDiezDos() {
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        when(cierres.existsByCajero_IdAndFecha(8L, HOY)).thenReturn(false);
        when(ventas.totalVendidoDelDia(any(), any(), any(), any(), any()))
                .thenReturn(new BigDecimal("100000000.00"));

        assertThrows(TotalVendidoFueraDeRangoException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO)));
        verify(cierres, never()).saveAndFlush(any());
    }

    @Test
    void traduceSoloLaRestriccionUnicaDelCierreYPropagaOtrasIntegridades() {
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        when(cierres.existsByCajero_IdAndFecha(8L, HOY)).thenReturn(false);
        when(ventas.totalVendidoDelDia(any(), any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(cierres.saveAndFlush(any(CierreTurno.class)))
                .thenThrow(new DataIntegrityViolationException("unique constraint",
                        new IllegalStateException("violates uq_cierre_turno_cajero_fecha")))
                .thenThrow(new DataIntegrityViolationException("otra restricción"));

        assertThrows(CierreTurnoDuplicadoException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO)));
        assertThrows(DataIntegrityViolationException.class,
                () -> servicio.cerrar(CAJERO_ACTUAL, new SolicitudCierreTurno(BigDecimal.ZERO)));
    }
}
