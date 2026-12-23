package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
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

    private static SolicitudProducto solicitud(String codigo, String nombre, String precio) {
        return new SolicitudProducto(codigo, nombre, "Caja de 21", new BigDecimal(precio), "Antibióticos", true, 10);
    }
}
