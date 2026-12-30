package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.ProductoService;
import com.farmared.servicio.dto.DatosAlertaProducto;
import com.farmared.servicio.dto.UsuarioActual;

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

    // HU-15 C1
    @Test
    void gerente_consultaLosProductosBajoElMinimo() throws Exception {
        // Dado un gerente con sesión y un producto con 19 unidades y mínimo de 20
        UsuarioActual gerente = conSesion(Rol.GERENTE);
        when(productos.consultarAlertas(gerente))
                .thenReturn(List.of(new DatosAlertaProducto(9L, "MED-009", "Suero oral", "Sobre", 19, 20)));

        // Cuando consulta las alertas
        mockMvc.perform(get("/productos/alertas").header("Authorization", TOKEN))
                // Entonces recibe el producto con su existencia y su mínimo
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": 9, "codigo": "MED-009", "nombre": "Suero oral", "presentacion": "Sobre",
                          "existencia": 19, "existenciaMinima": 20}]""", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarLasAlertas(Rol rol) throws Exception {
        // Dado un usuario que no es gerente
        conSesion(rol);

        // Cuando consulta las alertas, entonces responde 403 y no se consulta nada
        mockMvc.perform(get("/productos/alertas").header("Authorization", TOKEN)).andExpect(status().isForbidden());

        verifyNoInteractions(productos);
    }

    private ResultActions registrar(String contenido) throws Exception {
        return mockMvc.perform(post("/productos").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
