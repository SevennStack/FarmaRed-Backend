package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.ProductoInactivoException;
import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.CambioEstadoTrasladoRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.TrasladoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class TrasladoServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 1, 10);

    @Mock
    private TrasladoRepository traslados;
    @Mock
    private CambioEstadoTrasladoRepository cambios;
    @Mock
    private LoteRepository lotes;
    @Mock
    private ProductoRepository productos;
    @Mock
    private SucursalRepository sucursales;
    @Mock
    private UsuarioRepository usuarios;
    private TrasladoService servicio;

    private Producto producto;
    private Usuario responsable;
    private UsuarioActual gerente;

    @BeforeEach
    void preparar() {
        Sucursal centro = Datos.sucursal(1, "Centro");
        Sucursal norte = Datos.sucursal(2, "Norte");
        producto = Datos.conId(new Producto("MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("48.00"),
                "Antibióticos", true, 10), 3);
        responsable = Datos.usuario(8, "gerente.centro", Rol.GERENTE, centro);
        gerente = new UsuarioActual(8L, "gerente.centro", Rol.GERENTE, 1L, UUID.randomUUID());
        lenient().when(sucursales.findById(1L)).thenReturn(Optional.of(centro));
        lenient().when(sucursales.findById(2L)).thenReturn(Optional.of(norte));
        lenient().when(productos.findById(3L)).thenReturn(Optional.of(producto));
        lenient().when(usuarios.getReferenceById(8L)).thenReturn(responsable);
        servicio = new TrasladoService(traslados, cambios, lotes, productos, sucursales, usuarios,
                new PermisoService(), Clock.fixed(Instant.parse("2026-01-10T09:30:00Z"), ZoneOffset.UTC));
    }

    // HU-22 C1
    @Test
    void solicitarTraslado_quedaSolicitadoSinMoverExistencias() {
        // Dado que la sucursal Norte tiene 50 unidades disponibles
        conExistenciaEnNorte(50);
        when(traslados.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        // Cuando el gerente del Centro solicita 20
        DatosTraslado respuesta = servicio.solicitar(solicitud(2L, 3L, 20), gerente);

        // Entonces el traslado queda solicitado, del Norte al Centro
        assertEquals(EstadoTraslado.SOLICITADO, respuesta.estado());
        assertEquals(20, respuesta.cantidad());
        assertEquals(2L, respuesta.origenId());
        assertEquals(1L, respuesta.destinoId());
        // Y los lotes solo se consultan, así que las existencias no cambian
        verify(lotes).sumarCantidadVigente(3L, 2L, HOY);
        verifyNoMoreInteractions(lotes);
    }

    @Test
    void solicitarTraslado_registraQuienYCuandoLoSolicito() {
        // Dado que hay existencia suficiente
        conExistenciaEnNorte(50);
        when(traslados.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        // Cuando se solicita el traslado
        servicio.solicitar(solicitud(2L, 3L, 20), gerente);

        // Entonces se guarda el primer paso con su fecha y su responsable
        ArgumentCaptor<CambioEstadoTraslado> cambio = ArgumentCaptor.forClass(CambioEstadoTraslado.class);
        verify(cambios).save(cambio.capture());
        assertEquals(EstadoTraslado.SOLICITADO, cambio.getValue().getEstado());
        assertEquals(LocalDateTime.of(2026, 1, 10, 9, 30), cambio.getValue().getFechaHora());
        assertSame(responsable, cambio.getValue().getResponsable());
    }

    // HU-22 C2
    @Test
    void solicitarMasDeLaExistencia_lanzaExcepcion() {
        // Dado que la sucursal Norte tiene 10 unidades disponibles
        conExistenciaEnNorte(10);

        // Cuando se solicitan 20
        ExistenciaInsuficienteException error = assertThrows(ExistenciaInsuficienteException.class,
                () -> servicio.solicitar(solicitud(2L, 3L, 20), gerente));

        // Entonces se rechaza, indica la existencia del origen y no se guarda nada
        assertTrue(error.getMessage().contains("Norte"));
        assertTrue(error.getMessage().contains("Unidades disponibles: 10."));
        verifyNoInteractions(traslados, cambios);
    }

    @Test
    void solicitarTodaLaExistencia_esPermitido() {
        // Dado que la sucursal Norte tiene 20 unidades, cuando se solicitan las 20, entonces se acepta
        conExistenciaEnNorte(20);
        when(traslados.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        assertEquals(20, servicio.solicitar(solicitud(2L, 3L, 20), gerente).cantidad());
    }

    @Test
    void solicitarProductoInactivo_esRechazado() {
        // Dado un producto dado de baja
        producto.darDeBaja();

        // Cuando se solicita, entonces se rechaza y no se guarda nada
        assertThrows(ProductoInactivoException.class,
                () -> servicio.solicitar(solicitud(2L, 3L, 20), gerente));
        verifyNoInteractions(traslados, cambios);
    }

    @Test
    void solicitarConOrigenInexistente_indicaElCampo() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.solicitar(solicitud(99L, 3L, 20), gerente));

        assertEquals("origenId", error.getCampo());
    }

    @Test
    void solicitarProductoInexistente_indicaElCampo() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.solicitar(solicitud(2L, 99L, 20), gerente));

        assertEquals("productoId", error.getCampo());
    }

    @Test
    void solicitarSinSucursalAsignada_esRechazado() {
        UsuarioActual sinSucursal = new UsuarioActual(8L, "sin.sucursal", Rol.GERENTE, null, UUID.randomUUID());

        assertThrows(DatoInvalidoException.class,
                () -> servicio.solicitar(solicitud(2L, 3L, 20), sinSucursal));
        verifyNoInteractions(traslados, cambios);
    }

    private void conExistenciaEnNorte(long existencia) {
        when(lotes.sumarCantidadVigente(3L, 2L, HOY)).thenReturn(existencia);
    }

    private static SolicitudTraslado solicitud(Long origenId, Long productoId, int cantidad) {
        return new SolicitudTraslado(origenId, productoId, BigDecimal.valueOf(cantidad));
    }
}
