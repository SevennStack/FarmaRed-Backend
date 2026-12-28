package com.farmared.presentacion;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;

import com.farmared.dominio.modelo.EstadoAlerta;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.LoteService;
import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.DatosCambioEstadoTraslado;
import com.farmared.servicio.dto.DatosReporteLote;
import com.farmared.servicio.dto.DatosReporteTraslado;
import com.farmared.servicio.dto.Pagina;

@WebMvcTest(ReporteController.class)
class ReporteControllerTest extends PruebaDeControlador {

    @MockitoBean
    private TrasladoService traslados;
    @MockitoBean
    private LoteService lotes;

    @Test
    void administradorConsultaReporteDeTrasladosConFiltros() throws Exception {
        // Dado un administrador general y un traslado con fecha de última actualización
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        var actualizado = LocalDateTime.of(2026, 1, 10, 8, 0);
        DatosReporteTraslado traslado = new DatosReporteTraslado(7L, 3L, "Amoxicilina", 2L, "Norte", 1L, "Centro",
                20, EstadoTraslado.RECIBIDO, actualizado);
        when(traslados.consultarReporte(List.of(EstadoTraslado.RECIBIDO, EstadoTraslado.RECHAZADO),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 2, 25))
                        .thenReturn(new Pagina<>(List.of(traslado), 51, 3, 2, 25));

        // Cuando consulta los estados recibidos y rechazados en un rango de fechas
        mockMvc.perform(get("/reportes/traslados?estados=RECIBIDO&estados=RECHAZADO&fechaDesde=2026-01-01"
                + "&fechaHasta=2026-01-31&pagina=2&tamanio=25").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].origen").value("Norte"))
                .andExpect(jsonPath("$.contenido[0].destino").value("Centro"))
                .andExpect(jsonPath("$.contenido[0].producto").value("Amoxicilina"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(20))
                .andExpect(jsonPath("$.contenido[0].estado").value("RECIBIDO"))
                .andExpect(jsonPath("$.contenido[0].ultimaActualizacion").value("2026-01-10T08:00:00"))
                .andExpect(jsonPath("$.totalElementos").value(51));

        verify(traslados).consultarReporte(List.of(EstadoTraslado.RECIBIDO, EstadoTraslado.RECHAZADO),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 2, 25);
    }

    @Test
    void reporteSinResultados_respondeContenidoVacio() throws Exception {
        // Dado que no hay traslados pendientes con los filtros predeterminados
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(traslados.consultarReporte(null, null, null, 0, 10))
                .thenReturn(new Pagina<>(List.of(), 0, 0, 0, 10));

        // Cuando consulta el reporte, entonces recibe una página vacía
        mockMvc.perform(get("/reportes/traslados").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isEmpty())
                .andExpect(jsonPath("$.totalElementos").value(0));

        verify(traslados).consultarReporte(null, null, null, 0, 10);
    }

    @Test
    void administradorConsultaHistorialDeTraslado() throws Exception {
        // Dado un administrador general y los cambios de estado de un traslado
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(traslados.consultarHistorial(7L)).thenReturn(List.of(
                new DatosCambioEstadoTraslado(EstadoTraslado.SOLICITADO, LocalDateTime.of(2026, 1, 10, 8, 0),
                        "Jorge Bravo"),
                new DatosCambioEstadoTraslado(EstadoTraslado.APROBADO, LocalDateTime.of(2026, 1, 10, 9, 0),
                        "María López")));

        // Cuando consulta el historial, entonces recibe los eventos en orden cronológico
        mockMvc.perform(get("/reportes/traslados/7/historial").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].estado").value("SOLICITADO"))
                .andExpect(jsonPath("$[0].fechaHora").value("2026-01-10T08:00:00"))
                .andExpect(jsonPath("$[0].responsable").value("Jorge Bravo"))
                .andExpect(jsonPath("$[1].estado").value("APROBADO"))
                .andExpect(jsonPath("$[1].responsable").value("María López"));

        verify(traslados).consultarHistorial(7L);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR_GENERAL", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarElReporte(Rol rol) throws Exception {
        // Dado un usuario que no es administrador general
        conSesion(rol);

        // Cuando consulta el reporte, entonces recibe 403 y no se consulta la información
        mockMvc.perform(get("/reportes/traslados").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(traslados);
    }

    // HU-29 C1
    @Test
    void administradorConsultaLosLotesPorVencerConFiltros() throws Exception {
        // Dado un administrador general y un lote vencido y otro por vencer en el Norte
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(lotes.consultarPorVencer(2L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), 1, 2))
                .thenReturn(new Pagina<>(List.of(
                        new DatosReporteLote(9L, 2L, "Norte", 10L, "Vitamina C", "VIT-01", 25,
                                LocalDate.of(2026, 1, 9), EstadoAlerta.VENCIDO),
                        new DatosReporteLote(3L, 2L, "Norte", 1L, "Amoxicilina", "AMO-01", 18,
                                LocalDate.of(2026, 2, 9), EstadoAlerta.POR_VENCER)), 4, 2, 1, 2));

        // Cuando genera el reporte con sucursal, fechas y página, entonces recibe los lotes en el mismo orden
        mockMvc.perform(get("/reportes/lotes-por-vencer?sucursalId=2&fechaDesde=2026-01-01&fechaHasta=2026-03-31"
                + "&pagina=1&tamanio=2").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"contenido": [
                          {"id": 9, "sucursalId": 2, "sucursal": "Norte", "productoId": 10, "producto": "Vitamina C",
                           "numero": "VIT-01", "cantidad": 25, "fechaVencimiento": "2026-01-09", "estado": "VENCIDO"},
                          {"id": 3, "sucursalId": 2, "sucursal": "Norte", "productoId": 1, "producto": "Amoxicilina",
                           "numero": "AMO-01", "cantidad": 18, "fechaVencimiento": "2026-02-09",
                           "estado": "POR_VENCER"}],
                         "totalElementos": 4, "totalPaginas": 2, "pagina": 1, "tamanio": 2}""",
                        JsonCompareMode.STRICT));
    }

    // HU-29 C2
    @Test
    void reporteSinLotesPorVencer_respondeUnaPaginaVacia() throws Exception {
        // Dado que ningún lote vence en los próximos 30 días
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(lotes.consultarPorVencer(null, null, null, 0, 10)).thenReturn(new Pagina<>(List.of(), 0, 0, 0, 10));

        // Cuando genera el reporte sin filtros, entonces recibe una página vacía
        mockMvc.perform(get("/reportes/lotes-por-vencer").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isEmpty())
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR_GENERAL", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarLosLotesPorVencer(Rol rol) throws Exception {
        // Dado un usuario que no es administrador general
        conSesion(rol);

        // Cuando consulta el reporte, entonces recibe 403 y no se consulta la información
        mockMvc.perform(get("/reportes/lotes-por-vencer").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(lotes);
    }
}