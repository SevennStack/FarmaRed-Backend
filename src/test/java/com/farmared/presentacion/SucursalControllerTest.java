package com.farmared.presentacion;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.SucursalService;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SucursalController.class)
class SucursalControllerTest extends PruebaDeControlador {

    @MockitoBean
    private SucursalService sucursales;

    // HU-22 C1
    @Test
    void gerente_puedeConsultarSucursalesParaElegirElOrigen() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);
        when(sucursales.consultar()).thenReturn(List.of());

        // Cuando consulta las sucursales, entonces responde 200
        mockMvc.perform(get("/sucursales").header("Authorization", TOKEN)).andExpect(status().isOk());

        verify(sucursales).consultar();
    }

    // HU-03 C2
    @Test
    void gerente_noPuedeCrearUnaSucursal() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando registra una sucursal, entonces responde 403 y no se guarda nada
        mockMvc.perform(post("/sucursales").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Este\", \"direccion\": \"Zona 4\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(sucursales);
    }
}
