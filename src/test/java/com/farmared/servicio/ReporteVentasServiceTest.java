package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.repositorio.VentaReporte;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.DatosReporteVentas;
import com.farmared.servicio.dto.Pagina;

@ExtendWith(MockitoExtension.class)
class ReporteVentasServiceTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 11, 30);

    @Mock
    private VentaRepository ventas;
    @InjectMocks
    private ReporteVentasService servicio;

    // HU-27 C1, C2
    @Test
    void consultar_devuelveLosTotalesPorSucursalDeLasVentasRegistradas() {
        // Dadas ventas de dos sucursales en noviembre. Se piden solo las registradas y se incluye todo el día 30
        when(ventas.buscarReportePorSucursal(LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0),
                Estado.REGISTRADA, PageRequest.of(1, 2)))
                        .thenReturn(new PageImpl<>(List.of(new VentaReporte(1L, "Centro", 3L, new BigDecimal("450.50")),
                                new VentaReporte(2L, "Norte", 1L, new BigDecimal("80.00"))),
                                PageRequest.of(1, 2), 5));

        // Cuando se genera el reporte del 1 al 30, entonces trae cantidad y total por sucursal con su paginación
        assertEquals(new Pagina<>(List.of(new DatosReporteVentas(1L, "Centro", 3, new BigDecimal("450.50")),
                new DatosReporteVentas(2L, "Norte", 1, new BigDecimal("80.00"))), 5, 3, 1, 2),
                servicio.consultar(INICIO, FIN, 1, 2));
    }

    @Test
    void consultarUnSoloDia_esUnRangoValido() {
        // Dado un rango donde la fecha inicial y la final son la misma
        when(ventas.buscarReportePorSucursal(any(), any(), any(), any())).thenReturn(Page.empty());

        // Cuando se genera el reporte
        servicio.consultar(INICIO, INICIO, 0, 10);

        // Entonces se consulta el día completo
        verify(ventas).buscarReportePorSucursal(LocalDateTime.of(2026, 11, 1, 0, 0),
                LocalDateTime.of(2026, 11, 2, 0, 0), Estado.REGISTRADA, PageRequest.of(0, 10));
    }

    // HU-27 C3
    @Test
    void fechaInicialPosteriorALaFinal_esRechazada() {
        // Dado un rango invertido, cuando se genera el reporte, entonces se rechaza sin consultar ventas
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.consultar(FIN, INICIO, 0, 10));

        assertEquals("fechaDesde", error.getCampo());
        assertEquals("La fecha inicial no puede ser posterior a la fecha final.", error.getMessage());
        verifyNoInteractions(ventas);
    }

    @ParameterizedTest
    @CsvSource({",2026-11-30", "2026-11-01,", ","})
    void faltaUnaFecha_esRechazado(LocalDate desde, LocalDate hasta) {
        // Dado un rango incompleto, cuando se genera el reporte, entonces se rechaza sin consultar ventas
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.consultar(desde, hasta, 0, 10));

        assertEquals("fechas", error.getCampo());
        verifyNoInteractions(ventas);
    }

    @ParameterizedTest
    @CsvSource({"-1, 0, 0, 1", "2, 51, 2, 50", "0, 50, 0, 50"})
    void paginacionFueraDeLimites_seAjusta(int pagina, int tamanio, int paginaEsperada, int tamanioEsperado) {
        // Dado que se pide una página o un tamaño en el límite o fuera de él
        when(ventas.buscarReportePorSucursal(any(), any(), any(), any())).thenReturn(Page.empty());

        // Cuando se genera el reporte
        servicio.consultar(INICIO, FIN, pagina, tamanio);

        // Entonces se consulta con la página desde 0 y el tamaño entre 1 y 50
        verify(ventas).buscarReportePorSucursal(any(), any(), any(),
                eq(PageRequest.of(paginaEsperada, tamanioEsperado)));
    }
}
