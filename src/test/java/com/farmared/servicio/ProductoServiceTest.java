package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.Producto;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.servicio.dto.DatosProducto;
import com.farmared.servicio.dto.SolicitudProducto;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productos;
    @InjectMocks
    private ProductoService servicio;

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
