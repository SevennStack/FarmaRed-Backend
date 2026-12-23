package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.farmared.dominio.excepcion.DatoInvalidoException;

class ProductoTest {

    @Test
    void productoNuevo_quedaActivoYSinEspaciosSobrantes() {
        // Dado un código con espacios sobrantes, cuando se crea el producto
        Producto producto = producto(" MED-001 ", "Amoxicilina", "Caja", "48.00", "Antibióticos", 0);

        // Entonces queda activo y con el código limpio
        assertTrue(producto.isActivo());
        assertEquals("MED-001", producto.getCodigo());
    }

    // HU-06 C3
    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-0.01", "-20"})
    void precioCeroONegativo_esRechazado(String precio) {
        // Dado un precio de cero o negativo, cuando se crea el producto
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> producto("MED-001", "Amoxicilina", "Caja", precio, "Antibióticos", 0));

        // Entonces se rechaza e indica el campo y el motivo
        assertEquals("precio", error.getCampo());
        assertEquals("El precio debe ser mayor que cero.", error.getMessage());
    }

    @Test
    void precioDeUnCentavo_esAceptado() {
        // Dado el precio más bajo permitido, cuando se crea el producto, entonces lo conserva
        assertEquals(new BigDecimal("0.01"),
                producto("MED-001", "Amoxicilina", "Caja", "0.01", "Antibióticos", 0).getPrecio());
    }

    @Test
    void existenciaMinimaNegativa_esRechazada() {
        // Dada una existencia mínima negativa, cuando se crea el producto
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> producto("MED-001", "Amoxicilina", "Caja", "48.00", "Antibióticos", -1));

        // Entonces se rechaza e indica el campo
        assertEquals("existenciaMinima", error.getCampo());
    }

    @ParameterizedTest
    @CsvSource({
            "codigo, ' ', Amoxicilina, Caja, Antibióticos",
            "nombre, MED-001, ' ', Caja, Antibióticos",
            "presentacion, MED-001, Amoxicilina, ' ', Antibióticos",
            "categoria, MED-001, Amoxicilina, Caja, ' '"})
    void campoVacio_esRechazadoEIndicaCualFalta(String campo, String codigo, String nombre, String presentacion,
            String categoria) {
        // Dado un campo obligatorio vacío, cuando se crea el producto
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> producto(codigo, nombre, presentacion, "48.00", categoria, 0));

        // Entonces se rechaza e indica cuál falta
        assertEquals(campo, error.getCampo());
    }

    private static Producto producto(String codigo, String nombre, String presentacion, String precio,
            String categoria, int existenciaMinima) {
        return new Producto(codigo, nombre, presentacion, new BigDecimal(precio), categoria, true, existenciaMinima);
    }
}
