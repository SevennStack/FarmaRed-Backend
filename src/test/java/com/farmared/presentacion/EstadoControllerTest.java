package com.farmared.presentacion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest(EstadoController.class)
class EstadoControllerTest extends PruebaDeControlador {

    @Test
    void consultarEstado_respondeActivo() throws Exception {
        // Dada la API encendida, cuando se consulta su estado
        mockMvc.perform(get("/estado"))
                // Entonces responde que está activa
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("activo"));
    }

    @Test
    void solicitudDesdeElFrontend_esPermitida() throws Exception {
        // Dada una solicitud que viene del frontend, cuando el navegador pide permiso
        mockMvc.perform(options("/estado")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET"))
                // Entonces la API lo autoriza
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void solicitudDesdeOtroOrigen_esRechazada() throws Exception {
        // Dada una solicitud que viene de otro sitio, cuando el navegador pide permiso
        mockMvc.perform(options("/estado")
                        .header("Origin", "http://otro-sitio.test")
                        .header("Access-Control-Request-Method", "GET"))
                // Entonces la API lo rechaza
                .andExpect(status().isForbidden());
    }
}
