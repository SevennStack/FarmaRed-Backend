package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.ProductoInactivoException;
import com.farmared.dominio.modelo.EstadoAlerta;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Proveedor;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.ProveedorRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosAlertaLote;
import com.farmared.servicio.dto.DatosExistencia;
import com.farmared.servicio.dto.DatosLote;
import com.farmared.servicio.dto.DatosReporteLote;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.RegistroLote;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class LoteServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 1, 10);

    @Mock
    private LoteRepository lotes;
    @Mock
    private ProductoRepository productos;
    @Mock
    private ProveedorRepository proveedores;
    @Mock
    private SucursalRepository sucursales;
    private final PermisoService permisos = new PermisoService();
    @Mock
    private Clock reloj;
    private LoteService servicio;

    private Sucursal sucursal;
    private Producto producto;
    private Proveedor proveedor;
    private UsuarioActual usuario;

    @BeforeEach
    void preparar() {
        sucursal = Datos.sucursal(1, "Centro");
        producto = Datos.conId(new Producto("MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("20.00"),
                "Antibióticos", false, 10), 3);
        proveedor = Datos.conId(new Proveedor("Distribuidora", "123-4", "5555-0101"), 5);
        usuario = new UsuarioActual(8L, "bodeguero.centro", Rol.BODEGUERO, 1L, UUID.randomUUID());
        lenient().when(sucursales.findById(1L)).thenReturn(Optional.of(sucursal));
        lenient().when(productos.findById(3L)).thenReturn(Optional.of(producto));
        lenient().when(proveedores.findById(5L)).thenReturn(Optional.of(proveedor));
        lenient().when(reloj.instant()).thenReturn(Instant.parse("2026-01-10T00:00:00Z"));
        lenient().when(reloj.getZone()).thenReturn(ZoneOffset.UTC);
        servicio = new LoteService(lotes, productos, proveedores, sucursales, permisos, reloj);
    }

    @Test
    void registrarLote_guardaEnLaSucursalYDevuelveLaExistencia() {
        when(lotes.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        when(lotes.sumarCantidad(3L, 1L)).thenReturn(100L);

        DatosLote respuesta = servicio.registrar(solicitud(100, "2.50", HOY.plusDays(1)), usuario);

        assertEquals("L-100", respuesta.numero());
        assertEquals(100, respuesta.cantidad());
        assertEquals(100, respuesta.existencia());
        assertEquals(1L, respuesta.sucursalId());
        verify(lotes).save(any());
    }

    @Test
    void registrarLoteVencido_esRechazado() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(solicitud(100, "2.50", HOY.minusDays(1)), usuario));

        assertEquals("fechaVencimiento", error.getCampo());
        verify(lotes, never()).save(any());
    }

    @Test
    void registrarLoteConCantidadCero_esRechazado() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(solicitud(0, "2.50", HOY.plusDays(1)), usuario));

        assertEquals("cantidad", error.getCampo());
        verify(lotes, never()).save(any());
    }

    @Test
    void registrarLoteConCostoCero_esRechazado() {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(solicitud(100, "0", HOY.plusDays(1)), usuario));

        assertEquals("costo", error.getCampo());
        verify(lotes, never()).save(any());
    }

    @Test
    void registrarLoteRepetidoEnLaSucursal_esRechazado() {
        when(lotes.existsByProductoIdAndSucursalIdAndNumeroIgnoreCase(3L, 1L, "L-100")).thenReturn(true);

        assertThrows(DatoDuplicadoException.class,
                () -> servicio.registrar(solicitud(100, "2.50", HOY.plusDays(1)), usuario));
        verify(lotes, never()).save(any());
    }

    @Test
    void registrarLoteDeProductoInactivo_esRechazado() {
        producto.darDeBaja();

        assertThrows(ProductoInactivoException.class,
                () -> servicio.registrar(solicitud(100, "2.50", HOY.plusDays(1)), usuario));
        verify(lotes, never()).save(any());
    }

    @Test
    void registrarLote_quedaEnLaSucursalAutenticada() {
        UsuarioActual deOtraSucursal = new UsuarioActual(8L, "bodeguero.norte", Rol.BODEGUERO, 2L, UUID.randomUUID());
        when(sucursales.findById(2L)).thenReturn(Optional.of(Datos.sucursal(2, "Norte")));
        when(lotes.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        when(lotes.sumarCantidad(3L, 2L)).thenReturn(100L);

        assertEquals(2L, servicio.registrar(solicitud(100, "2.50", HOY.plusDays(1)), deOtraSucursal).sucursalId());
    }

    @Test
    void consultarLotes_devuelveSoloLosDeLaSucursalAutenticada() {
        when(lotes.buscar(any(), any(), any(), any())).thenReturn(new PageImpl<>(java.util.List.of()));

        assertEquals(0, servicio.consultar(usuario, "", null, 0, 10).totalElementos());
    }

    @Test
    void consultarExistencias_conAmbosFiltros_sumaLotesVigentesYConservaDetalle() {
        when(lotes.buscarExistencias(3L, 1L)).thenReturn(List.of(
                lote(1, 30, HOY), lote(2, 20, HOY.plusDays(1)), lote(3, 10, HOY.minusDays(1))));

        DatosExistencia resultado = servicio.consultarExistencias(3L, 1L).get(0);

        assertEquals(50, resultado.disponibles());
        assertEquals(10, resultado.vencidas());
        assertEquals(3, resultado.lotes().size());
        assertEquals(List.of(false, false, true), resultado.lotes().stream().map(DatosExistencia.Detalle::vencido)
                .toList());
    }

    @Test
    void consultarExistencias_soloLotesVencidos_muestraCeroDisponibles() {
        when(lotes.buscarExistencias(3L, 1L)).thenReturn(List.of(lote(1, 10, HOY.minusDays(1))));

        DatosExistencia resultado = servicio.consultarExistencias(3L, 1L).get(0);

        assertEquals(0, resultado.disponibles());
        assertEquals(10, resultado.vencidas());
        assertTrue(resultado.lotes().get(0).vencido());
    }

    @Test
    void consultarExistencias_sinLotes_devuelveCeroYDetalleVacio() {
        DatosExistencia resultado = servicio.consultarExistencias(3L, 1L).get(0);

        assertEquals(0, resultado.disponibles());
        assertEquals(0, resultado.vencidas());
        assertTrue(resultado.lotes().isEmpty());
    }

    @Test
    void consultarExistencias_soloProducto_incluyeSucursalesSinLotesSeparadas() {
        Sucursal norte = Datos.sucursal(2, "Norte");
        when(sucursales.findAll(any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(sucursal, norte));
        when(lotes.buscarExistencias(3L, null)).thenReturn(List.of(
                lote(1, 30, HOY), new Lote("L-200", 12, new BigDecimal("2.50"), HOY.minusDays(1), producto,
                        norte, proveedor)));

        List<DatosExistencia> resultados = servicio.consultarExistencias(3L, null);

        assertEquals(2, resultados.size());
        assertEquals(1L, resultados.get(0).sucursalId());
        assertEquals(30, resultados.get(0).disponibles());
        assertEquals(0, resultados.get(0).vencidas());
        assertEquals(2L, resultados.get(1).sucursalId());
        assertEquals(0, resultados.get(1).disponibles());
        assertEquals(12, resultados.get(1).vencidas());
    }

    @Test
    void consultarExistencias_soloSucursal_incluyeProductosSinLotes() {
        Producto otroProducto = Datos.conId(new Producto("MED-002", "Ibuprofeno", "Caja", new BigDecimal("15.00"),
                "Analgésicos", false, 5), 4);
        when(productos.findAll(any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(producto,
                otroProducto));
        when(lotes.buscarExistencias(null, 1L)).thenReturn(List.of(lote(1, 30, HOY)));

        List<DatosExistencia> resultados = servicio.consultarExistencias(null, 1L);

        assertEquals(2, resultados.size());
        assertEquals(30, resultados.get(0).disponibles());
        assertEquals(0, resultados.get(1).disponibles());
        assertTrue(resultados.get(1).lotes().isEmpty());
    }

    @Test
    void consultarExistencias_sinFiltros_esRechazadoAntesDeConsultarRepositorios() {
        assertThrows(DatoInvalidoException.class, () -> servicio.consultarExistencias(null, null));

        verifyNoInteractions(lotes, productos, sucursales);
    }

    @Test
    void consultarExistencias_productoInexistente_esRechazadoAntesDeBuscarLotes() {
        when(productos.findById(99L)).thenReturn(Optional.empty());

        assertThrows(DatoInvalidoException.class, () -> servicio.consultarExistencias(99L, null));

        verifyNoInteractions(lotes, sucursales);
    }

    @Test
    void consultarExistencias_sucursalInexistente_esRechazadaAntesDeBuscarLotes() {
        when(sucursales.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NoEncontradoException.class, () -> servicio.consultarExistencias(null, 99L));

        verifyNoInteractions(lotes, productos);
    }

    @Test
    void consultarExistencias_porProductoNoMezclaExistenciasDeSucursales() {
        Sucursal norte = Datos.sucursal(2, "Norte");
        when(sucursales.findAll(any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(sucursal, norte));
        when(lotes.buscarExistencias(3L, null)).thenReturn(List.of(
                lote(1, 30, HOY), new Lote("L-200", 20, new BigDecimal("2.50"), HOY, producto, norte, proveedor)));

        List<DatosExistencia> resultados = servicio.consultarExistencias(3L, null);

        assertEquals(30, resultados.get(0).disponibles());
        assertEquals(20, resultados.get(1).disponibles());
        verify(lotes).buscarExistencias(3L, null);
    }

    // HU-14 C1
    @Test
    void consultarAlertas_muestraProductoCantidadYDiasRestantes() {
        // Dado un lote de 20 unidades que vence en 30 días
        when(lotes.buscarAlertas(1L, HOY.plusDays(30))).thenReturn(List.of(lote(7, 20, HOY.plusDays(30))));

        // Cuando el gerente consulta las alertas
        List<DatosAlertaLote> alertas = servicio.consultarAlertas(gerente(1L));

        // Entonces aparece con su producto, cantidad y días restantes
        assertEquals(List.of(new DatosAlertaLote(7L, 3L, "Amoxicilina", "L-100", 20, HOY.plusDays(30), 30,
                EstadoAlerta.POR_VENCER)), alertas);
    }

    // HU-14 C3
    @Test
    void consultarAlertas_marcaComoVencidoElLoteQueVencioAyer() {
        // Dados un lote que venció ayer y otro que vence hoy
        when(lotes.buscarAlertas(1L, HOY.plusDays(30)))
                .thenReturn(List.of(lote(7, 20, HOY.minusDays(1)), lote(8, 5, HOY)));

        // Cuando el gerente consulta las alertas
        List<DatosAlertaLote> alertas = servicio.consultarAlertas(gerente(1L));

        // Entonces solo el de ayer está vencido, y se conserva el orden
        assertEquals(List.of(EstadoAlerta.VENCIDO, EstadoAlerta.POR_VENCER),
                alertas.stream().map(DatosAlertaLote::estado).toList());
        assertEquals(List.of(-1L, 0L), alertas.stream().map(DatosAlertaLote::diasRestantes).toList());
    }

    @Test
    void consultarAlertas_soloBuscaEnLaSucursalDelGerente() {
        // Dado el gerente del Norte, sin lotes por vencer
        when(sucursales.findById(2L)).thenReturn(Optional.of(Datos.sucursal(2, "Norte")));
        when(lotes.buscarAlertas(2L, HOY.plusDays(30))).thenReturn(List.of());

        // Cuando consulta las alertas, entonces se buscan en su sucursal y la lista está vacía
        assertTrue(servicio.consultarAlertas(gerente(2L)).isEmpty());
        verify(lotes).buscarAlertas(2L, HOY.plusDays(30));
    }

    @Test
    void consultarAlertasSinSucursalAsignada_esRechazado() {
        // Dado un usuario sin sucursal, cuando consulta las alertas, entonces se rechaza sin buscar lotes
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.consultarAlertas(gerente(null)));

        assertEquals("sucursalId", error.getCampo());
        verifyNoInteractions(lotes);
    }

    // HU-29 C1
    @Test
    void consultarPorVencer_sinFiltrosReuneTodasLasSucursalesDeLosProximos30Dias() {
        // Dados un lote del Norte que vence hoy y otro del Centro que vence en 30 días
        PageRequest pagina = PageRequest.of(0, 10);
        Lote delNorte = Datos.conId(new Lote("L-200", 5, new BigDecimal("2.50"), HOY, producto,
                Datos.sucursal(2, "Norte"), proveedor), 8);
        when(lotes.buscarPorVencer(null, HOY, HOY.plusDays(30), pagina))
                .thenReturn(new PageImpl<>(List.of(delNorte, lote(7, 20, HOY.plusDays(30))), pagina, 2));

        // Cuando se genera el reporte sin filtros
        Pagina<DatosReporteLote> reporte = servicio.consultarPorVencer(null, null, null, 0, 10);

        // Entonces aparecen los de ambas sucursales, primero el que vence antes
        assertEquals(new Pagina<>(List.of(
                new DatosReporteLote(8L, 2L, "Norte", 3L, "Amoxicilina", "L-200", 5, HOY, EstadoAlerta.POR_VENCER),
                new DatosReporteLote(7L, 1L, "Centro", 3L, "Amoxicilina", "L-100", 20, HOY.plusDays(30),
                        EstadoAlerta.POR_VENCER)), 2, 1, 0, 10), reporte);
    }

    // HU-29 C2
    @Test
    void consultarPorVencer_sinLotesDevuelveElReporteVacio() {
        // Dado que ningún lote vence en los próximos 30 días
        PageRequest pagina = PageRequest.of(0, 10);
        when(lotes.buscarPorVencer(null, HOY, HOY.plusDays(30), pagina))
                .thenReturn(new PageImpl<>(List.of(), pagina, 0));

        // Cuando se genera el reporte, entonces está vacío
        assertEquals(new Pagina<>(List.of(), 0, 0, 0, 10), servicio.consultarPorVencer(null, null, null, 0, 10));
    }

    @Test
    void consultarPorVencer_conFiltrosUsaLaSucursalYLasFechasYLimitaLaPagina() {
        // Dado un lote del Centro que venció ayer
        LocalDate desde = HOY.minusDays(5);
        LocalDate hasta = HOY.plusDays(90);
        PageRequest pagina = PageRequest.of(0, 50);
        when(lotes.buscarPorVencer(1L, desde, hasta, pagina))
                .thenReturn(new PageImpl<>(List.of(lote(7, 20, HOY.minusDays(1))), pagina, 1));

        // Cuando se filtra por sucursal y fechas, con una página fuera de los límites
        Pagina<DatosReporteLote> reporte = servicio.consultarPorVencer(1L, desde, hasta, -1, 500);

        // Entonces el lote aparece como vencido
        assertEquals(EstadoAlerta.VENCIDO, reporte.contenido().get(0).estado());
        assertEquals(50, reporte.tamanio());
    }

    @ParameterizedTest
    @CsvSource({"2026-01-10,,fechaHasta", ",2026-01-10,fechaDesde", "2026-01-11,2026-01-10,fechaDesde"})
    void consultarPorVencer_conFechasIncompletasOInvertidasEsRechazado(LocalDate desde, LocalDate hasta,
            String campo) {
        // Dado un rango sin una de sus fechas o invertido, cuando se genera el reporte, entonces se rechaza sin buscar
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.consultarPorVencer(null, desde, hasta, 0, 10));

        assertEquals(campo, error.getCampo());
        verifyNoInteractions(lotes);
    }

    @Test
    void consultarPorVencer_deUnaSucursalInexistenteEsRechazado() {
        // Dada una sucursal que no existe, cuando se genera el reporte, entonces se rechaza sin buscar
        assertThrows(NoEncontradoException.class, () -> servicio.consultarPorVencer(99L, null, null, 0, 10));

        verifyNoInteractions(lotes);
    }

    private static UsuarioActual gerente(Long sucursalId) {
        return new UsuarioActual(9L, "gerente", Rol.GERENTE, sucursalId, UUID.randomUUID());
    }

    private Lote lote(long id, int cantidad, LocalDate vencimiento) {
        return Datos.conId(new Lote("L-100", cantidad, new BigDecimal("2.50"), vencimiento, producto, sucursal,
                proveedor), id);
    }

    private static RegistroLote solicitud(int cantidad, String costo, LocalDate vencimiento) {
        return new RegistroLote(3L, " L-100 ", cantidad, new BigDecimal(costo), vencimiento, 5L);
    }

}
