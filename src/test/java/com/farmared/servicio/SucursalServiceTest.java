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
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosSucursal;
import com.farmared.servicio.dto.RegistroSucursal;

@ExtendWith(MockitoExtension.class)
class SucursalServiceTest {

    @Mock
    private SucursalRepository sucursales;
    @InjectMocks
    private SucursalService servicio;

    // HU-11 C2
    @Test
    void consultar_devuelveNombreYDireccionDeCadaSucursal() {
        // Dadas dos sucursales registradas
        when(sucursales.findAllByOrderByNombre())
                .thenReturn(List.of(Datos.sucursal(1, "Centro"), Datos.sucursal(2, "Norte")));

        // Cuando se consultan, entonces devuelve el nombre y la dirección de cada una
        assertEquals(List.of(new DatosSucursal(1L, "Centro", "Zona 1"), new DatosSucursal(2L, "Norte", "Zona 1")),
                servicio.consultar());
    }

    // HU-11 C1
    @Test
    void registrarSucursal_laGuardaConSusDatos() {
        // Dado un repositorio que asigna el id al guardar
        when(sucursales.save(any())).thenAnswer(llamada -> Datos.conId(llamada.<Sucursal>getArgument(0), 5));

        // Cuando se registra una sucursal, entonces devuelve sus datos sin espacios sobrantes
        assertEquals(new DatosSucursal(5L, "Oriente", "Zona 8"),
                servicio.registrar(new RegistroSucursal(" Oriente ", "Zona 8")));
    }

    // HU-11 C3
    @Test
    void registrarNombreRepetido_esRechazado() {
        // Dada una sucursal que ya existe
        when(sucursales.existsByNombreIgnoreCase("Centro")).thenReturn(true);

        // Cuando se registra otra con el mismo nombre, entonces se rechaza y no se guarda
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.registrar(new RegistroSucursal("Centro", "Zona 8")));
        verify(sucursales, never()).save(any());
    }
}
