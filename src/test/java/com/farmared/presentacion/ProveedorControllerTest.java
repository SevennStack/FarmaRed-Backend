package com.farmared.presentacion;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.ProveedorService;

@WebMvcTest(ProveedorController.class)
class ProveedorControllerTest extends PruebaDeControlador {

    @MockitoBean
    private ProveedorService proveedores;

    @Test
    void bodeguero_puedeConsultarProveedoresParaRegistrarLotes() throws Exception {
        conSesion(Rol.BODEGUERO);
        when(proveedores.consultar()).thenReturn(List.of());

        mockMvc.perform(get("/proveedores").header("Authorization", TOKEN))
                .andExpect(status().isOk());

        verify(proveedores).consultar();
    }
}
