package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.LoteRepository.ExistenciaParaVenta;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-26T03:00:00Z"),
            ZoneId.of("America/Guatemala"));

    @Mock
    private LoteRepository lotes;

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
        var resultado = new VentaService(lotes, RELOJ).buscarProductos(cajero, " amo ");

        assertEquals(List.of(new ProductoParaVenta(15L, "AMO-01", "Amoxicilina", "500 mg",
                new BigDecimal("20.00"), true, 5L)), resultado);
    }

    @Test
    void usuarioSinSucursal_noConsultaExistencias() {
        UsuarioActual cajero = new UsuarioActual(8L, "cajero", Rol.CAJERO, null, UUID.randomUUID());

        assertThrows(OperacionNoPermitidaException.class,
                () -> new VentaService(lotes, RELOJ).buscarProductos(cajero, "amo"));
        verifyNoInteractions(lotes);
    }
}
