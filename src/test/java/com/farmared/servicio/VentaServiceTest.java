package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.LotesVencidosException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TurnoCerradoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.TarjetaAfiliacionNoRegistradaException;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Anulacion;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Receta;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.TarjetaAfiliacion;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta;
import com.farmared.repositorio.VentaRepository.SalidaOriginal;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.AnulacionRepository;
import com.farmared.repositorio.LoteRepository.ExistenciaParaVenta;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.RecetaRepository;
import com.farmared.repositorio.TarjetaAfiliacionRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.SolicitudAnulacion;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.Datos;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-26T03:00:00Z"),
            ZoneId.of("America/Guatemala"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 25);
    private static final UsuarioActual CAJERO = new UsuarioActual(8L, "cajero", Rol.CAJERO, 3L, UUID.randomUUID());
    private static final UsuarioActual GERENTE = new UsuarioActual(44L, "gerente", Rol.GERENTE, 3L, UUID.randomUUID());

    @Mock
    private LoteRepository lotes;
    @Mock
    private ProductoRepository productos;
    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private VentaRepository ventas;
    @Mock
    private RecetaRepository recetas;
    @Mock
    private TarjetaAfiliacionRepository tarjetas;
    @Mock
    private AnulacionRepository anulaciones;

    @Test
    void anularDevuelveExactamenteLasUnidadesDeCadaLoteYRegistraLaAuditoria() {
        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario gerente = new Usuario("Gerente Centro", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        Usuario cajero = new Usuario("Cajero Centro", "cajero", "hash", Rol.CAJERO, sucursal);
        Producto producto = new Producto("P-1", "Producto", "Unidad", new BigDecimal("20.00"), "Prueba", false, 0);
        ReflectionTestUtils.setField(producto, "id", 15L);
        Lote loteA = loteConId(producto, sucursal, 5, 101L);
        Lote loteB = loteConId(producto, sucursal, 10, 102L);
        Venta venta = new Venta(cajero, LocalDateTime.of(2026, 12, 25, 10, 0));
        venta.agregar(producto, 8, List.of(loteA, loteB));
        venta.aplicarDescuentoAfiliacion(new TarjetaAfiliacion("AF-01"));
        ReflectionTestUtils.setField(venta, "id", 88L);
        ReflectionTestUtils.setField(venta.getDetalles().get(0), "id", 77L);
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        prepararVentaParaAnular(88L, venta);
        List<SalidaOriginal> salidasOriginales = List.of(salida(77L, 15L, 8, 101L, 5),
                salida(77L, 15L, 8, 102L, 3));
        when(ventas.buscarSalidasOriginales(88L)).thenReturn(salidasOriginales);
        when(lotes.buscarParaRestaurar(anyCollection())).thenReturn(List.of(loteA, loteB));
        when(anulaciones.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = servicio().anular(88L, new SolicitudAnulacion("  Cantidad incorrecta  "), GERENTE);

        assertEquals(5, loteA.getCantidad());
        assertEquals(10, loteB.getCantidad());
        assertEquals(Estado.ANULADA, venta.getEstado());
        assertEquals("Cantidad incorrecta", respuesta.motivo());
        assertEquals(44L, respuesta.gerenteId());
        assertEquals("Gerente Centro", respuesta.gerente());
        assertEquals(LocalDateTime.of(2026, 12, 25, 21, 0), respuesta.fechaAnulacion());
        assertEquals(new BigDecimal("160.00"), venta.getSubtotal());
        assertEquals(new BigDecimal("16.00"), venta.getDescuento());
        assertEquals(new BigDecimal("144.00"), venta.getTotal());
        verify(anulaciones).save(org.mockito.ArgumentMatchers.any(Anulacion.class));
        var orden = inOrder(ventas, usuarios, lotes);
        orden.verify(ventas).buscarCajeroId(88L);
        orden.verify(usuarios).buscarParaOperacionDeCaja(8L);
        orden.verify(ventas).buscarParaAnular(88L);
        orden.verify(lotes).buscarParaRestaurar(anyCollection());

        var segunda = assertThrows(com.farmared.dominio.excepcion.VentaYaAnuladaException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("Duplicada"), GERENTE));
        assertEquals("La venta ya está anulada.", segunda.getMessage());
        assertEquals(5, loteA.getCantidad());
        assertEquals(10, loteB.getCantidad());
        verify(lotes, org.mockito.Mockito.times(1)).buscarParaRestaurar(anyCollection());
    }

    @Test
    void anularValidaUsuarioMotivoSucursalVentaYConsistenciaAntesDeRestaurar() {
        assertThrows(DatoInvalidoException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("   "), GERENTE));
        assertThrows(DatoInvalidoException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("x".repeat(251)), GERENTE));
        verifyNoInteractions(usuarios, ventas, lotes, anulaciones);

        when(usuarios.findById(44L)).thenReturn(Optional.empty());
        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("Motivo"), GERENTE));
        verifyNoInteractions(ventas, lotes, anulaciones);
    }

    @Test
    void anularVentaInexistenteYGerenteDeOtraSucursal_rechazaSinCambiarExistencias() {
        Sucursal otra = Datos.sucursal(4, "Norte");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, otra);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        when(ventas.buscarParaAnular(88L)).thenReturn(Optional.empty());
        assertThrows(NoEncontradoException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("Motivo"), GERENTE));

        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Venta venta = new Venta(cajero, LocalDateTime.now());
        prepararVentaParaAnular(88L, venta);
        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio().anular(88L, new SolicitudAnulacion("Motivo"), GERENTE));
        verifyNoInteractions(lotes, anulaciones);
    }

    @Test
    void anularMultiplesProductosYLoteVencidoRespetaCadaSalidaHistorica() {
        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Producto productoA = new Producto("P-1", "A", "Unidad", new BigDecimal("10.00"), "Prueba", false, 0);
        Producto productoB = new Producto("P-2", "B", "Unidad", new BigDecimal("20.00"), "Prueba", true, 0);
        ReflectionTestUtils.setField(productoA, "id", 15L);
        ReflectionTestUtils.setField(productoB, "id", 16L);
        Lote loteA = loteConId(productoA, sucursal, 1, 201L);
        Lote loteB = loteConId(productoB, sucursal, 1, 202L);
        ReflectionTestUtils.setField(loteA, "cantidad", 0);
        ReflectionTestUtils.setField(loteB, "cantidad", 0);
        ReflectionTestUtils.setField(loteA, "fechaVencimiento", HOY.minusDays(2));
        ReflectionTestUtils.setField(loteB, "fechaVencimiento", HOY.minusDays(1));
        Venta venta = new Venta(cajero, LocalDateTime.of(2026, 12, 25, 10, 0));
        venta.agregar(productoA, 2, List.of(loteConId(productoA, sucursal, 2, 203L)));
        venta.agregar(productoB, 3, List.of(loteConId(productoB, sucursal, 3, 204L)));
        ReflectionTestUtils.setField(venta, "id", 89L);
        ReflectionTestUtils.setField(venta.getDetalles().get(0), "id", 78L);
        ReflectionTestUtils.setField(venta.getDetalles().get(1), "id", 79L);
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        prepararVentaParaAnular(89L, venta);
        List<SalidaOriginal> salidasOriginales = List.of(salida(78L, 15L, 2, 201L, 2),
                salida(79L, 16L, 3, 202L, 3));
        when(ventas.buscarSalidasOriginales(89L)).thenReturn(salidasOriginales);
        when(lotes.buscarParaRestaurar(anyCollection())).thenReturn(List.of(loteA, loteB));
        when(anulaciones.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        var resultado = servicio().anular(89L, new SolicitudAnulacion("Venta duplicada"), GERENTE);

        assertEquals(2, loteA.getCantidad());
        assertEquals(3, loteB.getCantidad());
        assertEquals(Estado.ANULADA, venta.getEstado());
        assertEquals(2, venta.getDetalles().size());
        assertEquals("Venta duplicada", resultado.motivo());
    }

    @Test
    void anularDetectaSalidasInconsistentesAntesDeBloquearLotes() {
        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Producto producto = new Producto("P-1", "Producto", "Unidad", new BigDecimal("10.00"), "Prueba", false, 0);
        ReflectionTestUtils.setField(producto, "id", 15L);
        Venta venta = new Venta(cajero, LocalDateTime.now());
        venta.agregar(producto, 3, List.of(loteConId(producto, sucursal, 3, 301L)));
        ReflectionTestUtils.setField(venta, "id", 90L);
        ReflectionTestUtils.setField(venta.getDetalles().get(0), "id", 80L);
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        prepararVentaParaAnular(90L, venta);
        List<SalidaOriginal> salidasInconsistentes = List.of(salida(80L, 15L, 3, 301L, 2));
        when(ventas.buscarSalidasOriginales(90L)).thenReturn(salidasInconsistentes);

        assertThrows(DatoInvalidoException.class,
                () -> servicio().anular(90L, new SolicitudAnulacion("Motivo"), GERENTE));
        verifyNoInteractions(lotes, anulaciones);
        assertEquals(Estado.REGISTRADA, venta.getEstado());
    }

    @Test
    void anularRechazaGerenteInactivoYLoteOriginalAusente() {
        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        gerente.desactivar();
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio().anular(91L, new SolicitudAnulacion("Motivo"), GERENTE));
        verifyNoInteractions(ventas, lotes, anulaciones);

        ReflectionTestUtils.setField(gerente, "activo", true);
        Usuario cajero = new Usuario("Cajero", "cajero", "hash", Rol.CAJERO, sucursal);
        Producto producto = new Producto("P-1", "Producto", "Unidad", BigDecimal.TEN, "Prueba", false, 0);
        ReflectionTestUtils.setField(producto, "id", 15L);
        Venta venta = new Venta(cajero, LocalDateTime.now());
        venta.agregar(producto, 1, List.of(loteConId(producto, sucursal, 1, 401L)));
        ReflectionTestUtils.setField(venta, "id", 91L);
        ReflectionTestUtils.setField(venta.getDetalles().get(0), "id", 81L);
        prepararVentaParaAnular(91L, venta);
        List<SalidaOriginal> salida = List.of(salida(81L, 15L, 1, 401L, 1));
        when(ventas.buscarSalidasOriginales(91L)).thenReturn(salida);
        when(lotes.buscarParaRestaurar(anyCollection())).thenReturn(List.of());

        assertThrows(DatoInvalidoException.class,
                () -> servicio().anular(91L, new SolicitudAnulacion("Motivo"), GERENTE));
        verify(lotes).buscarParaRestaurar(anyCollection());
        verify(anulaciones, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
        assertEquals(Estado.REGISTRADA, venta.getEstado());
    }

    @Test
    void consultarLimitaSucursalYAplicaFiltrosConPaginacionAcotada() {
        Sucursal sucursal = Datos.sucursal(3, "Centro");
        Usuario gerente = new Usuario("Gerente", "gerente", "hash", Rol.GERENTE, sucursal);
        ReflectionTestUtils.setField(gerente, "id", 44L);
        when(usuarios.findById(44L)).thenReturn(Optional.of(gerente));
        when(ventas.buscarDeSucursal(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(88L),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(Estado.ANULADA), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        var pagina = servicio().consultar(GERENTE, 88L, HOY, Estado.ANULADA, -1, 500);

        assertEquals(0, pagina.pagina());
        assertEquals(50, pagina.tamanio());
        var captor = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(ventas).buscarDeSucursal(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(88L),
                org.mockito.ArgumentMatchers.eq(HOY.atStartOfDay()),
                org.mockito.ArgumentMatchers.eq(HOY.plusDays(1).atStartOfDay()),
                org.mockito.ArgumentMatchers.eq(Estado.ANULADA), captor.capture());
        assertEquals("fechaHora: DESC,id: DESC", captor.getValue().getSort().toString());
    }

    @Test
    void buscarProductoParaVenta_devuelvePrecioExistenciaYRecetaDeLaSucursalAutenticada() {
        // Dado un producto vendible en la sucursal del cajero
        UsuarioActual cajero = new UsuarioActual(8L, "cajero", Rol.CAJERO, 3L, UUID.randomUUID());
        ExistenciaParaVenta existencia = mock(ExistenciaParaVenta.class);
        when(existencia.getId()).thenReturn(15L);
        when(existencia.getCodigo()).thenReturn("AMO-01");
        when(existencia.getNombre()).thenReturn("Amoxicilina");
        when(existencia.getPresentacion()).thenReturn("500 mg");
        when(existencia.getPrecio()).thenReturn(new BigDecimal("20.00"));
        when(existencia.getRequiereReceta()).thenReturn(true);
        when(existencia.getExistencia()).thenReturn(5L);
        when(lotes.buscarProductosParaVenta(3L, LocalDate.of(2026, 12, 25), "amo"))
                .thenReturn(List.of(existencia));

        // Cuando busca por código o nombre, entonces recibe los datos del producto y su existencia vigente
        var resultado = servicio().buscarProductos(cajero, " amo ");

        assertEquals(List.of(new ProductoParaVenta(15L, "AMO-01", "Amoxicilina", "500 mg",
                new BigDecimal("20.00"), true, 5L)), resultado);
    }

    @Test
    void usuarioSinSucursal_noConsultaExistencias() {
        UsuarioActual cajero = new UsuarioActual(8L, "cajero", Rol.CAJERO, null, UUID.randomUUID());

        assertThrows(OperacionNoPermitidaException.class,
                () -> servicio().buscarProductos(cajero, "amo"));
        verifyNoInteractions(lotes);
    }

    @ParameterizedTest
    @CsvSource({"3, 2, 10, 60.00", "8, 0, 7, 160.00"})
    void confirmaEnOrdenFefo(int cantidad, int stockPrimero, int stockSegundo, String total) {
        // Dado un producto y dos lotes elegibles ordenados por vencimiento
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        Lote primero = lote(producto, sucursal, 5, HOY.plusDays(5));
        Lote segundo = lote(producto, sucursal, 10, HOY.plusDays(10));
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(primero, segundo));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        // Cuando se confirma, entonces se descuenta primero del lote más próximo
        var registrada = servicio().confirmar(CAJERO, solicitud(cantidad));

        assertEquals(stockPrimero, primero.getCantidad());
        assertEquals(stockSegundo, segundo.getCantidad());
        assertEquals(new BigDecimal(total), registrada.total());
        assertEquals(BigDecimal.ZERO, registrada.descuento());
        verify(ventas).save(any());
        verifyNoInteractions(recetas);
    }

    @Test
    void afiliadoConTarjetaExistente_aplicaDescuentoYAsociaTarjetaSinDuplicarla() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        Lote lote = lote(producto, sucursal, 20, HOY);
        TarjetaAfiliacion tarjeta = new TarjetaAfiliacion("TARJETA-01");
        when(tarjetas.findByNumeroTarjeta("TARJETA-01")).thenReturn(Optional.of(tarjeta));
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.TEN)), null, null, true, "  TARJETA-01  ");

        var registrada = servicio().confirmar(CAJERO, solicitud);

        ArgumentCaptor<Venta> capturada = ArgumentCaptor.forClass(Venta.class);
        verify(ventas).save(capturada.capture());
        Venta venta = capturada.getValue();
        assertEquals(new BigDecimal("200.00"), registrada.subtotal());
        assertEquals(new BigDecimal("20.00"), registrada.descuento());
        assertEquals(new BigDecimal("180.00"), registrada.total());
        assertEquals("TARJETA-01", venta.getTarjetaAfiliacion().getNumeroTarjeta());
        assertEquals(tarjeta, venta.getTarjetaAfiliacion());
        assertEquals(new BigDecimal("20.00"), venta.getDescuento());
        assertEquals(new BigDecimal("180.00"), venta.getTotal());
        verify(tarjetas, never()).save(any());

        var error = assertThrows(DatoInvalidoException.class,
                () -> venta.aplicarDescuentoAfiliacion(new TarjetaAfiliacion("OTRA-TARJETA")));
        assertEquals("Los descuentos no se acumulan.", error.getMessage());
        assertEquals(new BigDecimal("20.00"), venta.getDescuento());
        assertEquals(new BigDecimal("180.00"), venta.getTotal());
    }

    @Test
    void tarjetaNuevaSinConsentimiento_pideConfirmacionSinGuardarVentaNiConsultarExistencias() {
        cajaAbierta();
        when(tarjetas.findByNumeroTarjeta("TARJETA-NUEVA")).thenReturn(Optional.empty());
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, true, " TARJETA-NUEVA ");

        var error = assertThrows(TarjetaAfiliacionNoRegistradaException.class,
                () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("TARJETA_NO_REGISTRADA", error.getCodigo());
        verify(tarjetas, never()).save(any());
        verify(lotes, never()).buscarParaVenta(3L, 15L, HOY);
        verify(ventas, never()).save(any());
        verifyNoInteractions(productos, recetas);
    }

    @Test
    void afiliadoConfirmaTarjetaNueva_laCreaActivaYLaAsociaALaVenta() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        Lote lote = lote(producto, sucursal, 5, HOY);
        when(tarjetas.findByNumeroTarjeta("TARJETA-NUEVA")).thenReturn(Optional.empty());
        when(tarjetas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null,
                true, " TARJETA-NUEVA ", true);

        servicio().confirmar(CAJERO, solicitud);

        ArgumentCaptor<TarjetaAfiliacion> capturada = ArgumentCaptor.forClass(TarjetaAfiliacion.class);
        verify(tarjetas).save(capturada.capture());
        assertEquals("TARJETA-NUEVA", capturada.getValue().getNumeroTarjeta());
        assertTrue(capturada.getValue().isActiva());
        ArgumentCaptor<Venta> venta = ArgumentCaptor.forClass(Venta.class);
        verify(ventas).save(venta.capture());
        assertEquals(capturada.getValue(), venta.getValue().getTarjetaAfiliacion());
    }

    @Test
    void afiliadoConTarjetaInactiva_rechazaLaVentaAntesDeConsultarExistencias() {
        cajaAbierta();
        TarjetaAfiliacion tarjeta = new TarjetaAfiliacion("TARJETA-INACTIVA");
        tarjeta.desactivar();
        when(tarjetas.findByNumeroTarjeta("TARJETA-INACTIVA")).thenReturn(Optional.of(tarjeta));
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, true, "TARJETA-INACTIVA");

        var error = assertThrows(DatoInvalidoException.class, () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("La tarjeta de afiliación está inactiva.", error.getMessage());
        verifyNoInteractions(lotes, productos, recetas);
        verify(ventas, never()).save(any());
    }

    @Test
    void afiliadoSinTarjeta_rechazaAntesDeConsultarExistencias() {
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, true, "  ");

        var error = assertThrows(DatoInvalidoException.class, () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("numeroTarjeta", error.getCampo());
        assertEquals("Escribe el número de tarjeta.", error.getMessage());
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas, tarjetas);
    }

    @Test
    void tarjetaSinMarcarAfiliacion_rechazaLaSolicitud() {
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, false, "TARJETA-03");

        var error = assertThrows(DatoInvalidoException.class, () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("numeroTarjeta", error.getCampo());
        assertEquals("Marca la afiliación para usar el número de tarjeta.", error.getMessage());
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas, tarjetas);
    }

    @Test
    void descuentoDeMedioCentavo_seRedondeaAHalfUp() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        ReflectionTestUtils.setField(producto, "precio", new BigDecimal("0.05"));
        Lote lote = lote(producto, sucursal, 1, HOY);
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));
        when(tarjetas.findByNumeroTarjeta("TARJETA-02")).thenReturn(Optional.empty());
        when(tarjetas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null,
                true, "TARJETA-02", true);

        var registrada = servicio().confirmar(CAJERO, solicitud);

        assertEquals(new BigDecimal("0.01"), registrada.descuento());
        assertEquals(new BigDecimal("0.04"), registrada.total());
    }

    @Test
    void productoConReceta_yDatosCompletos_guardaUnaRecetaLimpiaAsociadaALaVenta() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(true);
        Lote lote = lote(producto, sucursal, 5, HOY);
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        servicio().confirmar(CAJERO, solicitud(2, " 12345 ", " Ana López "));

        ArgumentCaptor<Receta> capturada = ArgumentCaptor.forClass(Receta.class);
        verify(recetas).save(capturada.capture());
        assertEquals("12345", capturada.getValue().getNumeroColegiado());
        assertEquals("Ana López", capturada.getValue().getNombrePaciente());
        assertEquals(3, lote.getCantidad());
    }

    @Test
    void recetaSinNumeroColegiado_rechazaConCampoEspecificoAntesDeBloquearLotes() {
        cajaAbierta();
        productoDisponible(true);

        var error = assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, solicitud(1, "  ", "Ana López")));

        assertEquals("numeroColegiado", error.getCampo());
        assertEquals("Escribe el número de colegiado.", error.getMessage());
        verifyNoInteractions(lotes, recetas);
        verify(ventas, never()).save(any());
    }

    @Test
    void recetaSinNombrePaciente_rechazaConCampoEspecificoAntesDeBloquearLotes() {
        cajaAbierta();
        productoDisponible(true);

        var error = assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, solicitud(1, "12345", "  ")));

        assertEquals("nombrePaciente", error.getCampo());
        assertEquals("Escribe el nombre del paciente.", error.getMessage());
        verifyNoInteractions(lotes, recetas);
        verify(ventas, never()).save(any());
    }

    @Test
    void existenciaReducida_rechazaLaVentaSinDescontar() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        Lote lote = lote(producto, sucursal, 3, HOY);
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));

        var error = assertThrows(ExistenciaInsuficienteException.class,
                () -> servicio().confirmar(CAJERO, solicitud(5)));

        assertEquals("Existencia insuficiente de Producto en la sucursal Centro. Unidades disponibles: 3.",
                error.getMessage());
        assertEquals(3, lote.getCantidad());
        verify(ventas, never()).save(any());
    }

    @Test
    void soloHayLotesVencidos_rechazaConMensajeEspecificoSinGuardarVenta() {
        Sucursal sucursal = cajaAbierta();
        productoDisponible(false);
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of());
        when(lotes.existsBySucursal_IdAndProducto_IdAndFechaVencimientoBeforeAndCantidadGreaterThan(
                3L, 15L, HOY, 0)).thenReturn(true);

        var error = assertThrows(LotesVencidosException.class,
                () -> servicio().confirmar(CAJERO, solicitud(1)));

        assertEquals("No se puede registrar la venta de Producto: solo hay lotes vencidos disponibles en la sucursal "
                + sucursal.getNombre() + ".", error.getMessage());
        verify(ventas, never()).save(any());
    }

    @Test
    void carritoVacio_rechazaLaVentaAntesDeConsultar() {
        assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, new ConfirmacionVenta(List.of(), null, null)));
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas, tarjetas);
    }

    @Test
    void productoRepetido_rechazaLaVentaAntesDeConsultar() {
        var linea = solicitud(2).lineas().get(0);
        assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, new ConfirmacionVenta(List.of(linea, linea), null, null)));
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas, tarjetas);
    }

    @Test
    void recetaObligatoria_rechazaLaVentaAntesDeBloquearLotes() {
        cajaAbierta();
        productoDisponible(true);
        var error = assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, solicitud(2)));
        assertEquals("Escribe el número de colegiado.", error.getMessage());
        verifyNoInteractions(lotes, recetas);
        verify(ventas, never()).save(any());
    }

    @Test
    void turnoCerrado_rechazaLaVenta() {
        cajaAbierta();
        when(ventas.turnoCerrado(8L, HOY)).thenReturn(true);
        assertThrows(TurnoCerradoException.class, () -> servicio().confirmar(CAJERO, solicitud(2)));
        verifyNoInteractions(lotes, productos);
    }

    @Test
    void sucursalDistintaDeLaSesion_rechazaLaVenta() {
        cajaAbierta();
        var otraSucursal = new UsuarioActual(8L, "cajero", Rol.CAJERO, 4L, UUID.randomUUID());
        assertThrows(OperacionNoPermitidaException.class, () -> servicio().confirmar(otraSucursal, solicitud(2)));
        verifyNoInteractions(lotes, productos, ventas);
    }

    private VentaService servicio() {
        return new VentaService(lotes, productos, usuarios, ventas, recetas, tarjetas, anulaciones,
                new PermisoService(), RELOJ);
    }

    private void prepararVentaParaAnular(Long ventaId, Venta venta) {
        ReflectionTestUtils.setField(venta.getCajero(), "id", 8L);
        when(ventas.buscarCajeroId(ventaId)).thenReturn(Optional.of(8L));
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(venta.getCajero()));
        when(ventas.buscarParaAnular(ventaId)).thenReturn(Optional.of(venta));
    }

    private Sucursal cajaAbierta() {
        Sucursal sucursal = new Sucursal("Centro", "Zona 1");
        ReflectionTestUtils.setField(sucursal, "id", 3L);
        Usuario cajero = new Usuario("Cajero", "cajero", "prueba", Rol.CAJERO, sucursal);
        ReflectionTestUtils.setField(cajero, "id", 8L);
        when(usuarios.buscarParaOperacionDeCaja(8L)).thenReturn(Optional.of(cajero));
        return sucursal;
    }

    private Producto productoDisponible(boolean requiereReceta) {
        Producto producto = new Producto("PROD", "Producto", "Unidad", new BigDecimal("20.00"),
                "Ejemplo", requiereReceta, 0);
        when(productos.findById(15L)).thenReturn(Optional.of(producto));
        return producto;
    }

    private static Lote lote(Producto producto, Sucursal sucursal, int cantidad, LocalDate vencimiento) {
        return new Lote("Lote-" + vencimiento, cantidad, BigDecimal.ONE, vencimiento, producto, sucursal, null);
    }

    private static Lote loteConId(Producto producto, Sucursal sucursal, int cantidad, Long id) {
        Lote lote = lote(producto, sucursal, cantidad, HOY.plusDays(10));
        ReflectionTestUtils.setField(lote, "id", id);
        return lote;
    }

    private static SalidaOriginal salida(Long detalleId, Long productoId, int cantidadDetalle,
            Long loteId, int cantidad) {
        SalidaOriginal salida = mock(SalidaOriginal.class);
        when(salida.getDetalleId()).thenReturn(detalleId);
        when(salida.getProductoId()).thenReturn(productoId);
        when(salida.getCantidadDetalle()).thenReturn(cantidadDetalle);
        when(salida.getLoteId()).thenReturn(loteId);
        when(salida.getCantidad()).thenReturn(cantidad);
        return salida;
    }

    private static ConfirmacionVenta solicitud(int cantidad) {
        return solicitud(cantidad, null, null);
    }

    private static ConfirmacionVenta solicitud(int cantidad, String numeroColegiado, String nombrePaciente) {
        return new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.valueOf(cantidad))), numeroColegiado,
                nombrePaciente);
    }
}
