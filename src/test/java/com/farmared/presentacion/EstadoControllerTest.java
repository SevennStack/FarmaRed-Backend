package com.farmared.presentacion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import com.farmared.configuracion.CorsConfig;

@WebMvcTest(controllers = EstadoController.class, properties = "farmared.cors.origenes=http://localhost:4200")
@Import(CorsConfig.class)
class EstadoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void consultarEstado_respondeActivo() throws Exception {
        mockMvc.perform(get("/estado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("activo"));
    }

    @Test
    void solicitudDesdeElFrontend_esPermitida() throws Exception {
        mockMvc.perform(options("/estado")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void solicitudDesdeOtroOrigen_esRechazada() throws Exception {
        mockMvc.perform(options("/estado")
                        .header("Origin", "http://otro-sitio.test")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
