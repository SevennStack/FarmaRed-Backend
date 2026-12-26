package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExistenciaProductoTest {

    // HU-15 C1 y C2
    @ParameterizedTest
    @CsvSource({
            "20, 0, true",
            "20, 19, true",
            "20, 20, false",
            "20, 21, false",
            "0, 0, false"})
    void soloEstaBajoElMinimo_siTieneMenosUnidades(int minimo, long existencia, boolean esperado) {
        // Dado un producto con ese mínimo
        Producto producto = new Producto("MED-009", "Suero oral", "Sobre", new BigDecimal("12.00"),
                "Gastrointestinales", false, minimo);

        // Cuando quedan esas unidades, entonces se avisa solo si son menos que el mínimo
        assertEquals(esperado, new ExistenciaProducto(producto, existencia).bajoElMinimo());
    }
}
