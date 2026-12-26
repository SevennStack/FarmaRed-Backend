package com.farmared.presentacion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.VentaService;
import com.farmared.servicio.dto.ProductoParaVenta;

@WebMvcTest(VentaController.class)
class VentaControllerTest extends PruebaDeControlador {

    @MockitoBean
    private VentaService ventas;

    @Test
    void cajero_recibeProductosConPrecioExistenciaYReceta() throws Exception {
        var usuario = conSesion(Rol.CAJERO);
        when(ventas.buscarProductos(usuario, "AMO")).thenReturn(List.of(
                new ProductoParaVenta(15L, "AMO-01", "Amoxicilina", "500 mg",
                        new BigDecimal("20.00"), true, 5L)));

        mockMvc.perform(get("/ventas/productos").header("Authorization", TOKEN)
                .param("texto", "AMO").param("sucursalId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("AMO-01"))
                .andExpect(jsonPath("$[0].precio").value(20.0))
                .andExpect(jsonPath("$[0].existencia").value(5))
                .andExpect(jsonPath("$[0].requiereReceta").value(true));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "CAJERO", mode = EnumSource.Mode.EXCLUDE)
    void otrosRoles_noPuedenConsultarProductosParaVenta(Rol rol) throws Exception {
        conSesion(rol);

        mockMvc.perform(get("/ventas/productos").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());
        verifyNoInteractions(ventas);
    }
}
