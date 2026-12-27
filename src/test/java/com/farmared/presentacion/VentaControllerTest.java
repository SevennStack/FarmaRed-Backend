package com.farmared.presentacion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.VentaService;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.VentaRegistrada;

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

    @Test
    void cajeroConfirmaVenta_recibe201YElImporteRegistrado() throws Exception {
        var usuario = conSesion(Rol.CAJERO);
        var solicitud = new ConfirmacionVenta(
                List.of(new ConfirmacionVenta.Linea(3L, BigDecimal.valueOf(2))), null, null, false, null);
        var importe = new BigDecimal("30.00");
        when(ventas.confirmar(usuario, solicitud)).thenReturn(
                new VentaRegistrada(10L, LocalDateTime.of(2026, 12, 26, 10, 0), importe, BigDecimal.ZERO, importe));

        confirmar("""
                {"lineas":[{"productoId":3,"cantidad":2}],"clienteAfiliado":false}
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.descuento").value(0))
                .andExpect(jsonPath("$.total").value(30));
    }

    @Test
    void carritoVacio_informaQueDebeAgregarUnProducto() throws Exception {
        conSesion(Rol.CAJERO);

        confirmar("{\"lineas\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.lineas").value("Agrega al menos un producto al carrito."));
        verifyNoInteractions(ventas);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "2.5", "2147483648", "null"})
    void cantidadInvalida_devuelve400AntesDeConfirmar(String cantidad) throws Exception {
        conSesion(Rol.CAJERO);

        confirmar("{\"lineas\":[{\"productoId\":3,\"cantidad\":" + cantidad + "}]}")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ventas);
    }

    @Test
    void gerente_noPuedeConfirmarVenta() throws Exception {
        conSesion(Rol.GERENTE);

        confirmar("{\"lineas\":[{\"productoId\":3,\"cantidad\":2}]}")
                .andExpect(status().isForbidden());
        verifyNoInteractions(ventas);
    }

    private org.springframework.test.web.servlet.ResultActions confirmar(String contenido) throws Exception {
        return mockMvc.perform(post("/ventas").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
