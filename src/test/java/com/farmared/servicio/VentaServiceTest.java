package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.LotesVencidosException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TurnoCerradoException;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Receta;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.LoteRepository.ExistenciaParaVenta;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.RecetaRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-26T03:00:00Z"),
            ZoneId.of("America/Guatemala"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 25);
    private static final UsuarioActual CAJERO = new UsuarioActual(8L, "cajero", Rol.CAJERO, 3L, UUID.randomUUID());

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
    void afiliadoConTarjeta_aplicaDiezPorCientoGuardaTarjetaYRechazaAcumularOtroDescuento() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        Lote lote = lote(producto, sucursal, 20, HOY);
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
        assertEquals("TARJETA-01", venta.getNumeroTarjeta());
        assertEquals(new BigDecimal("20.00"), venta.getDescuento());
        assertEquals(new BigDecimal("180.00"), venta.getTotal());

        var error = assertThrows(DatoInvalidoException.class,
                () -> venta.aplicarDescuentoAfiliacion("OTRA-TARJETA"));
        assertEquals("Los descuentos no se acumulan.", error.getMessage());
        assertEquals(new BigDecimal("20.00"), venta.getDescuento());
        assertEquals(new BigDecimal("180.00"), venta.getTotal());
    }

    @Test
    void afiliadoSinTarjeta_rechazaAntesDeConsultarExistencias() {
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, true, "  ");

        var error = assertThrows(DatoInvalidoException.class, () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("numeroTarjeta", error.getCampo());
        assertEquals("Escribe el número de tarjeta.", error.getMessage());
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas);
    }

    @Test
    void tarjetaSinMarcarAfiliacion_rechazaLaSolicitud() {
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, false, "TARJETA-03");

        var error = assertThrows(DatoInvalidoException.class, () -> servicio().confirmar(CAJERO, solicitud));

        assertEquals("numeroTarjeta", error.getCampo());
        assertEquals("Marca la afiliación para usar el número de tarjeta.", error.getMessage());
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas);
    }

    @Test
    void descuentoDeMedioCentavo_seRedondeaAHalfUp() {
        Sucursal sucursal = cajaAbierta();
        Producto producto = productoDisponible(false);
        ReflectionTestUtils.setField(producto, "precio", new BigDecimal("0.05"));
        Lote lote = lote(producto, sucursal, 1, HOY);
        when(lotes.buscarParaVenta(3L, 15L, HOY)).thenReturn(List.of(lote));
        when(ventas.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.ONE)), null, null, true, "TARJETA-02");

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
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas);
    }

    @Test
    void productoRepetido_rechazaLaVentaAntesDeConsultar() {
        var linea = solicitud(2).lineas().get(0);
        assertThrows(DatoInvalidoException.class,
                () -> servicio().confirmar(CAJERO, new ConfirmacionVenta(List.of(linea, linea), null, null)));
        verifyNoInteractions(lotes, productos, usuarios, ventas, recetas);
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
        return new VentaService(lotes, productos, usuarios, ventas, recetas, RELOJ);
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

    private static ConfirmacionVenta solicitud(int cantidad) {
        return solicitud(cantidad, null, null);
    }

    private static ConfirmacionVenta solicitud(int cantidad, String numeroColegiado, String nombrePaciente) {
        return new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(15L, BigDecimal.valueOf(cantidad))), numeroColegiado,
                nombrePaciente);
    }
}
