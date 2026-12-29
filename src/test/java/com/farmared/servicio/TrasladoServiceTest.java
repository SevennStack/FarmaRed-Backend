package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.EstadoTrasladoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.ProductoInactivoException;
import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Proveedor;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Traslado;
import com.farmared.dominio.modelo.Traslado.LoteMovido;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.CambioEstadoTrasladoRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.TrasladoReporte;
import com.farmared.repositorio.TrasladoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosCambioEstadoTraslado;
import com.farmared.servicio.dto.DatosReporteTraslado;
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
    private Usuario bodegueroNorte;
    private UsuarioActual bodegueroNorteActual;
    private Traslado pendiente;
    private Usuario bodegueroCentro;
    private UsuarioActual bodegueroCentroActual;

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
        bodegueroNorte = Datos.usuario(10, "bodeguero.norte", Rol.BODEGUERO, norte);
        bodegueroNorteActual = new UsuarioActual(10L, "bodeguero.norte", Rol.BODEGUERO, 2L, UUID.randomUUID());
        pendiente = Datos.conId(new Traslado(20, producto, norte, centro), 7);
        lenient().when(usuarios.getReferenceById(9L)).thenReturn(responsableNorte);
        lenient().when(usuarios.getReferenceById(10L)).thenReturn(bodegueroNorte);
        // Lo recibe el bodeguero del Centro
        bodegueroCentro = Datos.usuario(12, "bodeguero.centro", Rol.BODEGUERO, centro);
        bodegueroCentroActual = new UsuarioActual(12L, "bodeguero.centro", Rol.BODEGUERO, 1L, UUID.randomUUID());
        lenient().when(usuarios.getReferenceById(12L)).thenReturn(bodegueroCentro);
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

    // HU-24 C1
    @Test
    void enviarTrasladoAprobado_pasaAEnviadoYRegistraQuienYCuando() {
        // Dado un traslado aprobado que sale de la sucursal del bodeguero
        pendiente.aprobar();

        // Cuando el bodeguero del Norte lo marca como enviado
        DatosTraslado respuesta = servicio.enviar(7L, bodegueroNorteActual);

        // Entonces queda enviado y se registra el responsable y la fecha
        assertEquals(EstadoTraslado.ENVIADO, respuesta.estado());
        assertEquals(EstadoTraslado.ENVIADO, pendiente.getEstado());
        ArgumentCaptor<CambioEstadoTraslado> cambio = ArgumentCaptor.forClass(CambioEstadoTraslado.class);
        verify(cambios).save(cambio.capture());
        assertSame(bodegueroNorte, cambio.getValue().getResponsable());
        assertEquals(LocalDateTime.of(2026, 1, 10, 9, 30), cambio.getValue().getFechaHora());
    }

    // HU-24 C2
    @Test
    void enviarTrasladoSolicitado_lanzaExcepcionYSigueSolicitado() {
        // Dado un traslado solicitado
        EstadoTrasladoInvalidoException error = assertThrows(EstadoTrasladoInvalidoException.class,
                () -> servicio.enviar(7L, bodegueroNorteActual));

        // Entonces indica que primero debe aprobarse y no registra el cambio
        assertTrue(error.getMessage().contains("traslado aprobado"));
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

    // HU-24 C3
    @Test
    void bodegueroDeOtraSucursal_noPuedeEnviar() {
        // Dado un traslado aprobado que sale del Norte
        pendiente.aprobar();

        // Cuando lo intenta enviar un bodeguero del Centro
        UsuarioActual bodegueroCentro = new UsuarioActual(11L, "bodeguero.centro", Rol.BODEGUERO, 1L,
                UUID.randomUUID());

        // Entonces se rechaza y no cambia de estado
        assertThrows(OperacionNoPermitidaException.class, () -> servicio.enviar(7L, bodegueroCentro));
        assertEquals(EstadoTraslado.APROBADO, pendiente.getEstado());
        verifyNoInteractions(cambios);
    }

    @Test
    void consultarEnvios_devuelveSoloLosAprobadosDeSuSucursal() {
        // Dado un traslado aprobado que sale del Norte
        pendiente.aprobar();
        PageRequest pagina = PageRequest.of(0, 10, Sort.by("id"));
        when(traslados.findByOrigenIdAndEstado(2L, EstadoTraslado.APROBADO, pagina))
                .thenReturn(new PageImpl<>(List.of(pendiente), pagina, 1));

        // Cuando el bodeguero consulta los envíos
        Pagina<DatosTraslado> respuesta = servicio.consultarEnvios(bodegueroNorteActual, 0, 10);

        // Entonces recibe el traslado aprobado de su sucursal
        assertEquals(1, respuesta.totalElementos());
        assertEquals(EstadoTraslado.APROBADO, respuesta.contenido().get(0).estado());
    }

    @Test
    void consultarMisSolicitudes_devuelveLasDeSuSucursalConSuEstadoYMotivo() {
        // Dado un traslado rechazado cuya sucursal destino es la del gerente
        pendiente.rechazar("No hay existencia suficiente");
        PageRequest pagina = PageRequest.of(0, 10, Sort.by("id").descending());
        when(traslados.findByDestinoId(1L, pagina)).thenReturn(new PageImpl<>(List.of(pendiente), pagina, 1));

        // Cuando consulta sus solicitudes
        Pagina<DatosTraslado> respuesta = servicio.consultarMisSolicitudes(gerente, 0, 10);

        // Entonces ve el origen, estado y motivo de rechazo
        assertEquals(1, respuesta.totalElementos());
        assertEquals("Norte", respuesta.contenido().get(0).origen());
        assertEquals(EstadoTraslado.RECHAZADO, respuesta.contenido().get(0).estado());
        assertEquals("No hay existencia suficiente", respuesta.contenido().get(0).motivoRechazo());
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

    // HU-30 C1, C2
    @Test
    void consultarReporte_sinFiltrosUsaEstadosPendientesYLimitaLaPagina() {
        // Dado un traslado solicitado y una página fuera de los límites
        List<EstadoTraslado> estados = List.of(EstadoTraslado.SOLICITADO, EstadoTraslado.APROBADO,
                EstadoTraslado.ENVIADO);
        PageRequest pagina = PageRequest.of(0, 50);
        LocalDateTime ahora = LocalDateTime.of(2026, 1, 10, 9, 30);
        TrasladoReporte fila = new TrasladoReporte(7L, 3L, "Amoxicilina", 2L, "Norte", 1L, "Centro", 20,
                EstadoTraslado.SOLICITADO, LocalDateTime.of(2026, 1, 10, 8, 0));
        when(traslados.buscarParaReporte(estados, false, ahora, false, ahora, pagina))
                .thenReturn(new PageImpl<>(List.of(fila), pagina, 1));

        // Cuando consulta el reporte sin filtros y con parámetros fuera de rango
        Pagina<DatosReporteTraslado> respuesta = servicio.consultarReporte(null, null, null, -1, 500);

        // Entonces recibe el traslado y solo se consultan los tres estados pendientes
        assertEquals(1, respuesta.totalElementos());
        assertEquals(7L, respuesta.contenido().get(0).id());
        assertEquals("Amoxicilina", respuesta.contenido().get(0).producto());
        assertEquals("Norte", respuesta.contenido().get(0).origen());
        assertEquals("Centro", respuesta.contenido().get(0).destino());
        assertEquals(20, respuesta.contenido().get(0).cantidad());
        assertEquals(EstadoTraslado.SOLICITADO, respuesta.contenido().get(0).estado());
        assertEquals(LocalDateTime.of(2026, 1, 10, 8, 0), respuesta.contenido().get(0).ultimaActualizacion());
        assertEquals(50, respuesta.tamanio());
        verify(traslados).buscarParaReporte(estados, false, ahora, false, ahora, pagina);
    }

    @Test
    void consultarReporte_filtraPorEstadosYFechasDeActualizacion() {
        List<EstadoTraslado> estados = List.of(EstadoTraslado.RECIBIDO, EstadoTraslado.RECHAZADO);
        LocalDate desde = LocalDate.of(2026, 1, 1);
        LocalDate hasta = LocalDate.of(2026, 1, 31);
        PageRequest pagina = PageRequest.of(1, 10);
        when(traslados.buscarParaReporte(estados, true, desde.atStartOfDay(), true,
                hasta.atTime(23, 59, 59, 999_999_999), pagina))
                .thenReturn(new PageImpl<>(List.of(), pagina, 0));

        Pagina<DatosReporteTraslado> respuesta = servicio.consultarReporte(estados, desde, hasta, 1, 10);

        assertEquals(List.of(), respuesta.contenido());
        assertEquals(0, respuesta.totalElementos());
        assertEquals(0, respuesta.totalPaginas());
        verify(traslados).buscarParaReporte(estados, true, desde.atStartOfDay(), true,
                hasta.atTime(23, 59, 59, 999_999_999), pagina);
    }

    @Test
    void consultarReporte_fechaDesdePosteriorAFechaHasta_esRechazado() {
        assertThrows(DatoInvalidoException.class, () -> servicio.consultarReporte(List.of(EstadoTraslado.SOLICITADO),
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 31), 0, 10));

        verifyNoInteractions(traslados);
    }

    @Test
    void consultarHistorial_devuelveCambiosCronologicosConResponsable() {
        // Dado un traslado con una solicitud y una aprobación registradas
        LocalDateTime solicitud = LocalDateTime.of(2026, 1, 10, 8, 0);
        LocalDateTime aprobacion = LocalDateTime.of(2026, 1, 10, 9, 0);
        CambioEstadoTraslado solicitado = new CambioEstadoTraslado(pendiente, responsableNorte, solicitud);
        pendiente.aprobar();
        CambioEstadoTraslado aprobado = new CambioEstadoTraslado(pendiente, responsableNorte, aprobacion);
        when(traslados.existsById(7L)).thenReturn(true);
        when(cambios.findByTraslado_IdOrderByFechaHoraAsc(7L)).thenReturn(List.of(solicitado, aprobado));

        // Cuando se consulta el historial del traslado
        List<DatosCambioEstadoTraslado> historial = servicio.consultarHistorial(7L);

        // Entonces devuelve los eventos ordenados con fecha, estado y nombre del responsable
        assertEquals(2, historial.size());
        assertEquals(EstadoTraslado.SOLICITADO, historial.get(0).estado());
        assertEquals(solicitud, historial.get(0).fechaHora());
        assertEquals(responsableNorte.getNombreCompleto(), historial.get(0).responsable());
        assertEquals(EstadoTraslado.APROBADO, historial.get(1).estado());
        assertEquals(aprobacion, historial.get(1).fechaHora());
        verify(cambios).findByTraslado_IdOrderByFechaHoraAsc(7L);
    }

    @Test
    void consultarHistorial_trasladoInexistenteLanzaExcepcion() {
        when(traslados.existsById(99L)).thenReturn(false);

        assertThrows(NoEncontradoException.class, () -> servicio.consultarHistorial(99L));

        verifyNoInteractions(cambios);
    }

    // HU-25 C1
    @Test
    void recibirTraslado_descuentaOrigenYSumaDestino() {
        // Dado un traslado enviado de 20 unidades, con 50 en el Norte y 5 del mismo lote en el Centro
        enviado();
        Lote origen = lote(31, "L-100", 50, "2.50", 90, 5, pendiente.getOrigen());
        Lote destino = lote(32, "L-100", 5, "2.50", 90, 5, pendiente.getDestino());
        conLotes(destino, origen);

        // Cuando el bodeguero del Centro confirma la recepción
        DatosTraslado respuesta = servicio.recibir(7L, bodegueroCentroActual);

        // Entonces pasa a recibido, se descuentan 20 en el Norte y se suman 20 en el Centro
        assertEquals(EstadoTraslado.RECIBIDO, respuesta.estado());
        assertEquals(30, origen.getCantidad());
        assertEquals(25, destino.getCantidad());
        // Y queda registrado qué lote se movió, quién lo recibió y cuándo
        assertEquals(Set.of(new LoteMovido(31L, 32L, 20)), pendiente.getLotesMovidos());
        ArgumentCaptor<CambioEstadoTraslado> cambio = ArgumentCaptor.forClass(CambioEstadoTraslado.class);
        verify(cambios).save(cambio.capture());
        assertEquals(EstadoTraslado.RECIBIDO, cambio.getValue().getEstado());
        assertSame(bodegueroCentro, cambio.getValue().getResponsable());
        assertEquals(LocalDateTime.of(2026, 1, 10, 9, 30), cambio.getValue().getFechaHora());
        // Y el lote que ya existía no se duplica
        verify(lotes, never()).save(any());
    }

    // HU-25 C2
    @Test
    void recibirTraslado_conservaDatosDelLote() {
        // Dado un traslado enviado cuyas unidades vienen del lote L-100, que el Centro no tiene
        enviado();
        Lote origen = lote(31, "L-100", 50, "2.50", 90, 5, pendiente.getOrigen());
        conLotes(origen);
        alGuardarLotesAsignarIdDesde(40);

        // Cuando se confirma la recepción
        servicio.recibir(7L, bodegueroCentroActual);

        // Entonces el Centro lo registra con el mismo número, costo, vencimiento y proveedor
        ArgumentCaptor<Lote> guardado = ArgumentCaptor.forClass(Lote.class);
        verify(lotes).save(guardado.capture());
        Lote recibido = guardado.getValue();
        assertEquals("L-100", recibido.getNumero());
        assertEquals(new BigDecimal("2.50"), recibido.getCosto());
        assertEquals(HOY.plusDays(90), recibido.getFechaVencimiento());
        assertSame(origen.getProveedor(), recibido.getProveedor());
        assertSame(producto, recibido.getProducto());
        assertSame(pendiente.getDestino(), recibido.getSucursal());
        assertEquals(20, recibido.getCantidad());
        assertEquals(30, origen.getCantidad());
    }

    // HU-25 C4
    @Test
    void recibirSinExistenciaEnOrigen_lanzaExcepcion() {
        // Dado un traslado enviado de 20 unidades, y que en el Norte ya solo quedan 19
        enviado();
        Lote origen = lote(31, "L-100", 19, "2.50", 90, 5, pendiente.getOrigen());
        Lote destino = lote(32, "L-100", 5, "2.50", 90, 5, pendiente.getDestino());
        conLotes(destino, origen);

        // Cuando se intenta recibir
        ExistenciaInsuficienteException error = assertThrows(ExistenciaInsuficienteException.class,
                () -> servicio.recibir(7L, bodegueroCentroActual));

        // Entonces indica la existencia, no cambia ninguna y el traslado sigue enviado
        assertTrue(error.getMessage().contains("Unidades disponibles: 19."));
        assertEquals(19, origen.getCantidad());
        assertEquals(5, destino.getCantidad());
        assertEquals(EstadoTraslado.ENVIADO, pendiente.getEstado());
        verify(lotes, never()).save(any());
        verifyNoInteractions(cambios);
    }

    @Test
    void recibirTraslado_tomaVariosLotesEmpezandoPorElQueVenceAntes() {
        // Dados tres lotes vigentes: el primero vence hoy y no alcanza para las 20 unidades
        enviado();
        Lote primero = lote(31, "L-1", 8, "2.50", 0, 5, pendiente.getOrigen());
        Lote segundo = lote(32, "L-2", 30, "3.00", 60, 6, pendiente.getOrigen());
        Lote tercero = lote(33, "L-3", 40, "2.00", 90, 5, pendiente.getOrigen());
        conLotes(primero, segundo, tercero);
        alGuardarLotesAsignarIdDesde(40);

        // Cuando se confirma la recepción
        servicio.recibir(7L, bodegueroCentroActual);

        // Entonces salen 8 del primero, 12 del segundo y ninguna del tercero
        assertEquals(0, primero.getCantidad());
        assertEquals(18, segundo.getCantidad());
        assertEquals(40, tercero.getCantidad());
        assertEquals(Set.of(new LoteMovido(31L, 40L, 8), new LoteMovido(32L, 41L, 12)),
                pendiente.getLotesMovidos());
    }

    @Test
    void recibirTraslado_noUsaLotesVencidos() {
        // Dado un lote vencido ayer con 50 unidades y uno vigente con 20
        enviado();
        Lote vencido = lote(31, "L-1", 50, "2.50", -1, 5, pendiente.getOrigen());
        Lote vigente = lote(32, "L-2", 20, "2.50", 30, 5, pendiente.getOrigen());
        conLotes(vencido, vigente);
        alGuardarLotesAsignarIdDesde(40);

        // Cuando se confirma la recepción, entonces solo salen unidades del vigente
        servicio.recibir(7L, bodegueroCentroActual);

        assertEquals(50, vencido.getCantidad());
        assertEquals(0, vigente.getCantidad());
    }

    @Test
    void recibirConSoloLotesVencidos_indicaQueNoHayExistencia() {
        // Dado que en el Norte solo quedan unidades vencidas
        enviado();
        Lote vencido = lote(31, "L-1", 50, "2.50", -1, 5, pendiente.getOrigen());
        conLotes(vencido);

        // Cuando se intenta recibir, entonces la existencia disponible es cero
        ExistenciaInsuficienteException error = assertThrows(ExistenciaInsuficienteException.class,
                () -> servicio.recibir(7L, bodegueroCentroActual));
        assertTrue(error.getMessage().contains("Unidades disponibles: 0."));
        assertEquals(50, vencido.getCantidad());
    }

    @ParameterizedTest
    @CsvSource({"9.99, 90, 5", "2.50, 91, 5", "2.50, 90, 6"})
    void recibirLoteConMismoNumeroYOtrosDatos_esRechazado(String costo, int dias, long proveedorId) {
        // Dado que el Centro tiene un L-100 con otro costo, otro vencimiento u otro proveedor
        enviado();
        Lote origen = lote(31, "L-100", 50, "2.50", 90, 5, pendiente.getOrigen());
        Lote destino = lote(32, "L-100", 5, costo, dias, proveedorId, pendiente.getDestino());
        conLotes(destino, origen);

        // Cuando se intenta recibir
        DatoDuplicadoException error = assertThrows(DatoDuplicadoException.class,
                () -> servicio.recibir(7L, bodegueroCentroActual));

        // Entonces indica el lote, no se mezclan y el traslado sigue enviado
        assertTrue(error.getMessage().contains("L-100"));
        assertEquals(50, origen.getCantidad());
        assertEquals(5, destino.getCantidad());
        assertEquals(EstadoTraslado.ENVIADO, pendiente.getEstado());
        verifyNoInteractions(cambios);
    }

    @Test
    void recibirDosVeces_noDescuentaOtraVez() {
        // Dado un traslado que ya se recibió
        enviado();
        Lote origen = lote(31, "L-100", 50, "2.50", 90, 5, pendiente.getOrigen());
        Lote destino = lote(32, "L-100", 5, "2.50", 90, 5, pendiente.getDestino());
        conLotes(destino, origen);
        servicio.recibir(7L, bodegueroCentroActual);

        // Cuando se recibe otra vez, entonces se rechaza y las existencias no cambian de nuevo
        assertThrows(EstadoTrasladoInvalidoException.class, () -> servicio.recibir(7L, bodegueroCentroActual));
        assertEquals(30, origen.getCantidad());
        assertEquals(25, destino.getCantidad());
    }

    @Test
    void bodegueroDeOtraSucursal_noPuedeRecibir() {
        // Dado un traslado enviado al Centro, cuando lo intenta recibir el bodeguero del Norte, que lo envió
        enviado();

        assertThrows(OperacionNoPermitidaException.class, () -> servicio.recibir(7L, bodegueroNorteActual));

        // Entonces sigue enviado y no se tocan los lotes
        assertEquals(EstadoTraslado.ENVIADO, pendiente.getEstado());
        verifyNoInteractions(cambios, lotes);
    }

    @Test
    void recibirTrasladoInexistente_esRechazado() {
        assertThrows(NoEncontradoException.class, () -> servicio.recibir(99L, bodegueroCentroActual));
    }

    @Test
    void consultarRecepciones_devuelveSoloLosEnviadosHaciaSuSucursal() {
        // Dado un traslado enviado al Centro, y una página y un tamaño fuera de los límites
        enviado();
        PageRequest pagina = PageRequest.of(0, 50, Sort.by("id"));
        when(traslados.findByDestinoIdAndEstado(1L, EstadoTraslado.ENVIADO, pagina))
                .thenReturn(new PageImpl<>(List.of(pendiente), pagina, 1));

        // Cuando consulta el bodeguero del Centro, entonces recibe ese traslado, con los límites corregidos
        Pagina<DatosTraslado> respuesta = servicio.consultarRecepciones(bodegueroCentroActual, -1, 500);

        assertEquals(1, respuesta.totalElementos());
        assertEquals(7L, respuesta.contenido().get(0).id());
        assertEquals(50, respuesta.tamanio());
    }

    private void enviado() {
        pendiente.aprobar();
        pendiente.enviar();
    }

    private void conLotes(Lote... bloqueados) {
        when(lotes.buscarParaTrasladar(3L, 2L, 1L)).thenReturn(List.of(bloqueados));
    }

    private void alGuardarLotesAsignarIdDesde(long primero) {
        AtomicLong siguiente = new AtomicLong(primero);
        when(lotes.save(any())).thenAnswer(llamada -> Datos.conId((Lote) llamada.getArgument(0),
                siguiente.getAndIncrement()));
    }

    private Lote lote(long id, String numero, int cantidad, String costo, int diasParaVencer, long proveedorId,
            Sucursal sucursal) {
        Proveedor proveedor = Datos.conId(new Proveedor("Distribuidora", "123-4", "5555-0101"), proveedorId);
        return Datos.conId(new Lote(numero, cantidad, new BigDecimal(costo), HOY.plusDays(diasParaVencer), producto,
                sucursal, proveedor), id);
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
