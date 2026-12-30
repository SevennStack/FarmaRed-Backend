package com.farmared.presentacion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.ReporteProductosService;
import com.farmared.servicio.dto.DatosProductoMasVendido;
import com.farmared.servicio.dto.Pagina;

@WebMvcTest(ReporteProductosController.class)
class ReporteProductosControllerTest extends PruebaDeControlador {

    private static final String RUTA = "/reportes/productos-mas-vendidos";
    private static final LocalDate INICIO = LocalDate.of(2026, 11, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 11, 30);

    @MockitoBean
    private ReporteProductosService reportes;

    // HU-28 C1
    @Test
    void administradorConsultaLosProductosMasVendidos() throws Exception {
        // Dado un administrador general y 80 unidades vendidas del producto X y 50 del Y
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(reportes.consultar(INICIO, FIN, 1, 2)).thenReturn(new Pagina<>(List.of(
                new DatosProductoMasVendido(7L, "X", 80),
                new DatosProductoMasVendido(3L, "Y", 50)), 4, 2, 1, 2));

        // Cuando genera el reporte, entonces recibe primero X con 80 y luego Y con 50
        mockMvc.perform(get(RUTA + "?fechaDesde=2026-11-01&fechaHasta=2026-11-30&pagina=1&tamanio=2")
                .header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"contenido": [
                          {"productoId": 7, "producto": "X", "cantidadVendida": 80},
                          {"productoId": 3, "producto": "Y", "cantidadVendida": 50}],
                         "totalElementos": 4, "totalPaginas": 2, "pagina": 1, "tamanio": 2}""",
                        JsonCompareMode.STRICT));
    }

    // HU-28 C2
    @Test
    void sinVentas_respondeUnaPaginaVacia() throws Exception {
        // Dado un administrador general y un rango sin ventas
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(reportes.consultar(INICIO, FIN, 0, 10)).thenReturn(new Pagina<>(List.of(), 0, 0, 0, 10));

        // Cuando genera el reporte solo con las fechas, entonces recibe la primera página, vacía
        mockMvc.perform(get(RUTA + "?fechaDesde=2026-11-01&fechaHasta=2026-11-30").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isEmpty())
                .andExpect(jsonPath("$.tamanio").value(10));
    }

    @Test
    void rangoInvertido_responde400ConElMotivo() throws Exception {
        // Dado que el servicio rechaza una fecha inicial posterior a la final
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(reportes.consultar(FIN, INICIO, 0, 10)).thenThrow(new DatoInvalidoException("fechaDesde",
                "La fecha inicial no puede ser posterior a la fecha final."));

        // Cuando genera el reporte, entonces responde 400 e indica la fecha y el motivo
        mockMvc.perform(get(RUTA + "?fechaDesde=2026-11-30&fechaHasta=2026-11-01").header("Authorization", TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATO_INVALIDO"))
                .andExpect(jsonPath("$.campos.fechaDesde")
                        .value("La fecha inicial no puede ser posterior a la fecha final."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?fechaDesde=2026-11-01", "?fechaHasta=2026-11-30",
            "?fechaDesde=ayer&fechaHasta=2026-11-30"})
    void fechasAusentesOMalEscritas_responden400(String filtros) throws Exception {
        // Dado un administrador general
        conSesion(Rol.ADMINISTRADOR_GENERAL);

        // Cuando falta una fecha o no es una fecha, entonces responde 400 y no se genera el reporte
        mockMvc.perform(get(RUTA + filtros).header("Authorization", TOKEN)).andExpect(status().isBadRequest());

        verifyNoInteractions(reportes);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR_GENERAL", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarElReporte(Rol rol) throws Exception {
        // Dado un usuario que no es administrador general
        conSesion(rol);

        // Cuando consulta el reporte, entonces recibe 403 y no se consulta la información
        mockMvc.perform(get(RUTA + "?fechaDesde=2026-11-01&fechaHasta=2026-11-30").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reportes);
    }
}
