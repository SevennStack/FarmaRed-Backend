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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.EstadoTrasladoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.ProductoInactivoException;
import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Traslado;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.CambioEstadoTrasladoRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.TrasladoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.RechazoTraslado;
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
    private Usuario responsableNorte;
    private UsuarioActual gerenteNorte;
    private Traslado pendiente;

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
        // Del Norte al Centro: lo decide el gerente del Norte
        responsableNorte = Datos.usuario(9, "gerente.norte", Rol.GERENTE, norte);
        gerenteNorte = new UsuarioActual(9L, "gerente.norte", Rol.GERENTE, 2L, UUID.randomUUID());
        pendiente = Datos.conId(new Traslado(20, producto, norte, centro), 7);
        lenient().when(usuarios.getReferenceById(9L)).thenReturn(responsableNorte);
        lenient().when(traslados.buscarParaCambiarEstado(7L)).thenReturn(Optional.of(pendiente));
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

    // HU-23 C1
    @Test
    void aprobarTrasladoSolicitado_pasaAAprobado() {
        // Dado un traslado solicitado de 20 unidades y 20 disponibles en el Norte
        conExistenciaEnNorte(20);

        // Cuando lo aprueba el gerente del Norte
        DatosTraslado respuesta = servicio.aprobar(7L, gerenteNorte);

        // Entonces pasa a aprobado y queda registrado quién lo aprobó y cuándo
        assertEquals(EstadoTraslado.APROBADO, respuesta.estado());
        assertEquals(EstadoTraslado.APROBADO, pendiente.getEstado());
        verificarCambio(EstadoTraslado.APROBADO);
        // Y los lotes solo se consultan, así que las existencias no cambian
        verify(lotes).sumarCantidadVigente(3L, 2L, HOY);
        verifyNoMoreInteractions(lotes);
    }

    // HU-23 C2
    @Test
    void rechazarTrasladoSolicitado_pasaARechazado() {
        // Dado un traslado solicitado, cuando el gerente del Norte lo rechaza con un motivo
        DatosTraslado respuesta = servicio.rechazar(7L, new RechazoTraslado(" Lo necesitamos aquí "), gerenteNorte);

        // Entonces pasa a rechazado, conserva el motivo y queda registrado
        assertEquals(EstadoTraslado.RECHAZADO, respuesta.estado());
        assertEquals("Lo necesitamos aquí", respuesta.motivoRechazo());
        verificarCambio(EstadoTraslado.RECHAZADO);
        // Y ya no puede cambiar de estado
        assertThrows(EstadoTrasladoInvalidoException.class, () -> servicio.aprobar(7L, gerenteNorte));
        assertThrows(EstadoTrasladoInvalidoException.class,
                () -> servicio.rechazar(7L, new RechazoTraslado("Otro motivo"), gerenteNorte));
        assertEquals("Lo necesitamos aquí", pendiente.getMotivoRechazo());
        verifyNoMoreInteractions(cambios);
    }

    // HU-23 C3
    @Test
    void aprobarSinExistencia_lanzaExcepcion() {
        // Dado un traslado solicitado de 20 unidades, y que la existencia del Norte bajó a 19
        conExistenciaEnNorte(19);

        // Cuando se intenta aprobar
        ExistenciaInsuficienteException error = assertThrows(ExistenciaInsuficienteException.class,
                () -> servicio.aprobar(7L, gerenteNorte));

        // Entonces indica la existencia actual, y el traslado sigue solicitado
        assertTrue(error.getMessage().contains("Unidades disponibles: 19."));
        assertEquals(EstadoTraslado.SOLICITADO, pendiente.getEstado());
        verifyNoInteractions(cambios);
    }

    @Test
    void gerenteDeOtraSucursal_noPuedeAprobarNiRechazar() {
        // Dado un traslado que sale del Norte, cuando decide el gerente del Centro, que lo solicitó
        assertThrows(OperacionNoPermitidaException.class, () -> servicio.aprobar(7L, gerente));
        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio.rechazar(7L, new RechazoTraslado("No"), gerente));

        // Entonces se rechaza y el traslado sigue solicitado
        assertEquals(EstadoTraslado.SOLICITADO, pendiente.getEstado());
        verifyNoInteractions(cambios, lotes);
    }

    @Test
    void rechazarConMotivoVacio_esRechazadoYNoSeRegistra() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.rechazar(7L, new RechazoTraslado("  "), gerenteNorte));

        assertEquals("motivo", error.getCampo());
        assertEquals(EstadoTraslado.SOLICITADO, pendiente.getEstado());
        verifyNoInteractions(cambios);
    }

    @Test
    void decidirTrasladoInexistente_esRechazado() {
        assertThrows(NoEncontradoException.class, () -> servicio.aprobar(99L, gerenteNorte));
        assertThrows(NoEncontradoException.class,
                () -> servicio.rechazar(99L, new RechazoTraslado("No"), gerenteNorte));
    }

    @Test
    void consultarSolicitudes_devuelveSoloLasPendientesQueSalenDeSuSucursal() {
        // Dada una solicitud pendiente en el Norte, y una página y un tamaño fuera de los límites
        PageRequest pagina = PageRequest.of(0, 50, Sort.by("id"));
        when(traslados.findByOrigenIdAndEstado(2L, EstadoTraslado.SOLICITADO, pagina))
                .thenReturn(new PageImpl<>(List.of(pendiente), pagina, 1));

        // Cuando consulta el gerente del Norte
        Pagina<DatosTraslado> respuesta = servicio.consultarSolicitudes(gerenteNorte, -1, 500);

        // Entonces recibe esa solicitud, con los límites corregidos
        assertEquals(1, respuesta.totalElementos());
        assertEquals(7L, respuesta.contenido().get(0).id());
        assertEquals(50, respuesta.tamanio());
    }

    private void verificarCambio(EstadoTraslado estado) {
        ArgumentCaptor<CambioEstadoTraslado> cambio = ArgumentCaptor.forClass(CambioEstadoTraslado.class);
        verify(cambios).save(cambio.capture());
        assertSame(pendiente, cambio.getValue().getTraslado());
        assertEquals(estado, cambio.getValue().getEstado());
        assertEquals(LocalDateTime.of(2026, 1, 10, 9, 30), cambio.getValue().getFechaHora());
        assertSame(responsableNorte, cambio.getValue().getResponsable());
    }

    private void conExistenciaEnNorte(long existencia) {
        when(lotes.sumarCantidadVigente(3L, 2L, HOY)).thenReturn(existencia);
    }

    private static SolicitudTraslado solicitud(Long origenId, Long productoId, int cantidad) {
        return new SolicitudTraslado(origenId, productoId, BigDecimal.valueOf(cantidad));
    }
}
