package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.modelo.Proveedor;
import com.farmared.repositorio.ProveedorRepository;
import com.farmared.servicio.dto.DatosProveedor;
import com.farmared.servicio.dto.RegistroProveedor;

@ExtendWith(MockitoExtension.class)
class ProveedorServiceTest {

    @Mock
    private ProveedorRepository proveedores;
    @InjectMocks
    private ProveedorService servicio;

    // HU-10 C1
    @Test
    void registrarProveedor_loGuardaConSusDatos() {
        // Dado un repositorio que asigna el id al guardar
        when(proveedores.save(any())).thenAnswer(llamada -> Datos.conId(llamada.<Proveedor>getArgument(0), 4));

        // Cuando se registra un proveedor
        DatosProveedor respuesta = servicio.registrar(new RegistroProveedor("Distribuidora", " 123-4 ", "5555-0101"));

        // Entonces devuelve sus datos sin espacios sobrantes
        assertEquals(new DatosProveedor(4L, "Distribuidora", "123-4", "5555-0101"), respuesta);
    }

    // HU-10 C2
    @Test
    void consultar_devuelveNombreNitYTelefono() {
        // Dado un proveedor registrado
        when(proveedores.findAllByOrderByNombre())
                .thenReturn(List.of(Datos.conId(new Proveedor("Distribuidora", "123-4", "5555-0101"), 4)));

        // Cuando se consulta la lista, entonces devuelve su nombre, NIT y teléfono
        assertEquals(List.of(new DatosProveedor(4L, "Distribuidora", "123-4", "5555-0101")), servicio.consultar());
    }

    // HU-10 C3
    @Test
    void registrarNitRepetido_esRechazado() {
        // Dado un NIT que ya existe
        when(proveedores.existsByNitIgnoreCase("123-4")).thenReturn(true);

        // Cuando se registra otro proveedor con él, entonces se rechaza y no se guarda
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.registrar(new RegistroProveedor("Otra", "123-4", "5555-0102")));
        verify(proveedores, never()).save(any());
    }
}
