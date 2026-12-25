package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.ProductoService;

@WebMvcTest(ProductoController.class)
class ProductoControllerTest extends PruebaDeControlador {

    private static final String PRODUCTO = """
            {"codigo": "MED-001", "nombre": "Amoxicilina", "presentacion": "Caja de 21", "precio": 48.00,
             "categoria": "Antibióticos", "requiereReceta": true, "existenciaMinima": 10}""";

    @MockitoBean
    private ProductoService productos;

    @Test
    void administrador_registraUnProducto() throws Exception {
        // Dado un administrador general con sesión
        conSesion(Rol.ADMINISTRADOR_GENERAL);

        // Cuando registra un producto, entonces responde 201 y lo recibe el servicio
        registrar(PRODUCTO).andExpect(status().isCreated());

        verify(productos).registrar(any());
    }

    // HU-03 C2
    @Test
    void cajero_noPuedeCrearUnProductoYNoSeGuardaNada() throws Exception {
        // Dado un cajero con sesión
        conSesion(Rol.CAJERO);

        // Cuando registra un producto, entonces responde 403 y no se guarda nada
        registrar(PRODUCTO).andExpect(status().isForbidden());

        verifyNoInteractions(productos);
    }

    @Test
    void productoSinDatos_indicaTodosLosCamposQueFaltan() throws Exception {
        // Dado un administrador general con sesión
        conSesion(Rol.ADMINISTRADOR_GENERAL);

        // Cuando registra un producto sin datos
        registrar("{}")
                // Entonces responde 400 con los siete campos y no se guarda nada
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.length()").value(7));

        verifyNoInteractions(productos);
    }

    @Test
    void bodeguero_puedeConsultarProductosParaRegistrarLotes() throws Exception {
        conSesion(Rol.BODEGUERO);

        when(productos.consultar("", "")).thenReturn(List.of());

        mockMvc.perform(get("/productos").header("Authorization", TOKEN))
                .andExpect(status().isOk());
        verify(productos).consultar("", "");
    }

    // HU-22 C1
    @Test
    void gerente_puedeConsultarProductosParaSolicitarTraslados() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);
        when(productos.consultar("", "")).thenReturn(List.of());

        // Cuando consulta los productos, entonces responde 200
        mockMvc.perform(get("/productos").header("Authorization", TOKEN)).andExpect(status().isOk());

        verify(productos).consultar("", "");
    }

    // HU-03 C2
    @Test
    void gerente_noPuedeCrearUnProducto() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando registra un producto, entonces responde 403 y no se guarda nada
        registrar(PRODUCTO).andExpect(status().isForbidden());

        verifyNoInteractions(productos);
    }

    private ResultActions registrar(String contenido) throws Exception {
        return mockMvc.perform(post("/productos").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
