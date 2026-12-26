package com.farmared.presentacion;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.DatosCambioEstadoTraslado;
import com.farmared.servicio.dto.DatosReporteTraslado;
import com.farmared.servicio.dto.Pagina;

@WebMvcTest(ReporteController.class)
class ReporteControllerTest extends PruebaDeControlador {

    @MockitoBean
    private TrasladoService traslados;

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
}