package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.ExistenciaProducto;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Rol;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosAlertaProducto;
import com.farmared.servicio.dto.DatosProducto;
import com.farmared.servicio.dto.SolicitudProducto;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 1, 10);

    @Mock
    private ProductoRepository productos;
    @Mock
    private SucursalRepository sucursales;
    private ProductoService servicio;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-01-10T00:00:00Z"), ZoneOffset.UTC);
        servicio = new ProductoService(productos, sucursales, new PermisoService(), reloj);
    }

    // HU-06 C1
    @Test
    void registrarProducto_loGuardaActivoConTodosSusDatos() {
        // Dado un código que todavía no existe
        when(productos.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        // Cuando se registra el producto
        DatosProducto respuesta = servicio.registrar(solicitud("MED-001", "Amoxicilina", "48.00"));

        // Entonces queda activo y con todos sus datos
        assertEquals(new DatosProducto(null, "MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("48.00"),
                "Antibióticos", true, 10, true), respuesta);
    }

    // HU-06 C2
    @Test
    void registrarCodigoRepetido_esRechazado() {
        // Dado un código que ya existe
        when(productos.existsByCodigoIgnoreCase("MED-001")).thenReturn(true);

        // Cuando se registra otro producto con él, entonces se rechaza y no se guarda
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.registrar(solicitud(" MED-001", "Amoxicilina", "48.00")));
        verify(productos, never()).save(any());
    }

    // HU-06 C3
    @Test
    void registrarConPrecioCero_noGuardaNada() {
        // Dado un precio de cero, cuando se registra el producto, entonces se rechaza y no se guarda
        assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(solicitud("MED-001", "Amoxicilina", "0")));
        verify(productos, never()).save(any());
    }

    // HU-07 C1 (la parte de las ventas se prueba en ese módulo)
    @Test
    void cambiarElPrecio_loGuardaEnElProducto() {
        // Dado un producto de Q20.00
        Producto producto = existente();

        // Cuando se le cambia el precio a Q25.00
        DatosProducto respuesta = servicio.modificar(3L, solicitud("MED-001", "Amoxicilina", "25.00"));

        // Entonces el producto queda con el precio nuevo
        assertEquals(new BigDecimal("25.00"), respuesta.precio());
        assertEquals(new BigDecimal("25.00"), producto.getPrecio());
    }

    // HU-07 C2
    @Test
    void modificarSinNombre_indicaElCampoYConservaLosDatosAnteriores() {
        // Dado un producto registrado
        Producto producto = existente();

        // Cuando se modifica sin nombre
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.modificar(3L, solicitud("MED-999", " ", "25.00")));

        // Entonces se rechaza, indica el campo y conserva los datos anteriores
        assertEquals("nombre", error.getCampo());
        assertEquals("MED-001", producto.getCodigo());
        assertEquals("Amoxicilina", producto.getNombre());
        assertEquals(new BigDecimal("20.00"), producto.getPrecio());
    }

    @Test
    void modificarConElCodigoDeOtroProducto_esRechazado() {
        // Dado un producto y otro que ya usa el código nuevo
        Producto producto = existente();
        when(productos.existsByCodigoIgnoreCaseAndIdNot("MED-002", 3L)).thenReturn(true);

        // Cuando se le cambia a ese código, entonces se rechaza y conserva el suyo
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.modificar(3L, solicitud("MED-002", "Amoxicilina", "25.00")));
        assertEquals("MED-001", producto.getCodigo());
    }

    @Test
    void modificarUnProductoQueNoExiste_esRechazado() {
        // Dado un producto que no existe
        when(productos.findById(99L)).thenReturn(Optional.empty());

        // Cuando se modifica, entonces se rechaza
        assertThrows(NoEncontradoException.class,
                () -> servicio.modificar(99L, solicitud("MED-001", "Amoxicilina", "25.00")));
    }

    // HU-08 C1
    @Test
    void darDeBaja_loMarcaInactivoSinBorrarlo() {
        // Dado un producto activo
        existente();

        // Cuando se da de baja, entonces queda inactivo y no se borra
        assertFalse(servicio.darDeBaja(3L).activo());
        verify(productos, never()).delete(any());
    }

    // HU-09 C1
    @Test
    void buscarPorParteDelNombre_devuelveLosDatosYElEstado() {
        // Dado un producto que se llama Amoxicilina
        when(productos.buscar("amox", "")).thenReturn(List.of(producto()));

        // Cuando se busca por parte de su nombre, entonces devuelve sus datos y su estado
        assertEquals(List.of(new DatosProducto(3L, "MED-001", "Amoxicilina", "Caja de 21", new BigDecimal("20.00"),
                "Antibióticos", true, 10, true)), servicio.consultar(" amox ", ""));
    }

    // HU-09 C2
    @Test
    void filtrarPorCategoria_usaSoloEsaCategoria() {
        // Dado un producto de la categoría Antibióticos
        when(productos.buscar("", "Antibióticos")).thenReturn(List.of(producto()));

        // Cuando se filtra solo por esa categoría, entonces aparece
        assertEquals(1, servicio.consultar("", "Antibióticos").size());
    }

    // HU-09 C3
    @Test
    void buscarSinCoincidencias_devuelveUnaListaVacia() {
        // Dado un texto que ningún producto tiene
        when(productos.buscar("xyz", "")).thenReturn(List.of());

        // Cuando se busca, entonces devuelve una lista vacía
        assertEquals(List.of(), servicio.consultar("xyz", ""));
    }

    @Test
    void consultarCategorias_devuelveLasQueYaSeUsan() {
        // Dadas dos categorías en uso
        when(productos.buscarCategorias()).thenReturn(List.of("Analgésicos", "Antibióticos"));

        // Cuando se consultan, entonces devuelve las dos
        assertEquals(List.of("Analgésicos", "Antibióticos"), servicio.consultarCategorias());
    }

    // HU-15 C1
    @Test
    void existenciaMenorQueElMinimo_apareceConSuExistenciaYSuMinimo() {
        // Dado un producto con mínimo de 20 del que quedan 19
        conExistencia(19);

        // Cuando se consultan las alertas, entonces aparece con su existencia y su mínimo
        assertEquals(List.of(new DatosAlertaProducto(9L, "MED-009", "Suero oral", "Sobre", 19, 20)),
                servicio.consultarAlertas(gerente(1L)));
    }

    // HU-15 C2
    @Test
    void existenciaIgualAlMinimo_noAparece() {
        // Dado un producto con mínimo de 20 del que quedan 20
        conExistencia(20);

        // Cuando se consultan las alertas, entonces no aparece
        assertEquals(List.of(), servicio.consultarAlertas(gerente(1L)));
    }

    // HU-15 C3 (la suma de los lotes la hace la consulta, que recibe la fecha de hoy)
    @Test
    void consultarAlertas_pideLaExistenciaVigenteHoyDeSuSucursal() {
        // Dado un producto de la sucursal Norte con 15 unidades vigentes; las vencidas no se cuentan
        when(sucursales.findById(2L)).thenReturn(Optional.of(Datos.sucursal(2, "Norte")));
        when(productos.buscarExistencias(2L, HOY)).thenReturn(List.of(new ExistenciaProducto(suero(), 15)));

        // Cuando el gerente de Norte consulta las alertas, entonces aparece con 15
        assertEquals(15, servicio.consultarAlertas(gerente(2L)).get(0).existencia());
    }

    @Test
    void consultarAlertasSinSucursal_esRechazado() {
        // Dado un usuario sin sucursal, cuando consulta las alertas
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.consultarAlertas(gerente(null)));

        // Entonces se rechaza y no se consulta ningún producto
        assertEquals("sucursalId", error.getCampo());
        verifyNoInteractions(productos);
    }

    @Test
    void consultarAlertasDeUnaSucursalQueNoExiste_esRechazado() {
        // Dada una sucursal que no existe
        when(sucursales.findById(99L)).thenReturn(Optional.empty());

        // Cuando se consultan sus alertas, entonces se rechaza
        assertThrows(NoEncontradoException.class, () -> servicio.consultarAlertas(gerente(99L)));
    }

    private void conExistencia(long existencia) {
        when(sucursales.findById(1L)).thenReturn(Optional.of(Datos.sucursal(1, "Centro")));
        when(productos.buscarExistencias(1L, HOY)).thenReturn(List.of(new ExistenciaProducto(suero(), existencia)));
    }

    private static Producto suero() {
        return Datos.conId(new Producto("MED-009", "Suero oral", "Sobre", new BigDecimal("12.00"),
                "Gastrointestinales", false, 20), 9);
    }

    private static UsuarioActual gerente(Long sucursalId) {
        return new UsuarioActual(1L, "gerente", Rol.GERENTE, sucursalId, UUID.randomUUID());
    }

    private static Producto producto() {
        return Datos.conId(new Producto("MED-001", "Amoxicilina", "Caja de 21",
                new BigDecimal("20.00"), "Antibióticos", true, 10), 3);
    }

    private Producto existente() {
        Producto producto = producto();
        when(productos.findById(3L)).thenReturn(Optional.of(producto));
        return producto;
    }

    private static SolicitudProducto solicitud(String codigo, String nombre, String precio) {
        return new SolicitudProducto(codigo, nombre, "Caja de 21", new BigDecimal(precio), "Antibióticos", true, 10);
    }
}
