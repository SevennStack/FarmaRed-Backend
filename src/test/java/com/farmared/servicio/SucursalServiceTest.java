package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.Datos;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosSucursal;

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
}
