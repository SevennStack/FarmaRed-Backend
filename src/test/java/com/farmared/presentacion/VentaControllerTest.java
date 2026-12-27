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
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.VentaYaAnuladaException;
import com.farmared.servicio.VentaService;
import com.farmared.servicio.dto.AnulacionRegistrada;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.DatosVenta;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.SolicitudAnulacion;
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

    @Test
    void gerenteAnulaVenta_recibeDatosDeAuditoria() throws Exception {
        var usuario = conSesion(Rol.GERENTE);
        when(ventas.anular(10L, new SolicitudAnulacion("Motivo corregido"), usuario)).thenReturn(
                new AnulacionRegistrada(10L, Estado.ANULADA, "Motivo corregido",
                        LocalDateTime.of(2026, 12, 26, 10, 0), usuario.id(), "Gerente Prueba"));

        mockMvc.perform(post("/ventas/10/anulacion").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Motivo corregido\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ventaId").value(10))
                .andExpect(jsonPath("$.estado").value("ANULADA"))
                .andExpect(jsonPath("$.motivo").value("Motivo corregido"))
                .andExpect(jsonPath("$.gerenteId").value(1))
                .andExpect(jsonPath("$.gerente").value("Gerente Prueba"));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void solamenteGerentePuedeAnular_cajeroRecibeMensajeEspecifico(Rol rol) throws Exception {
        conSesion(rol);

        mockMvc.perform(post("/ventas/10/anulacion").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Motivo\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Únicamente el gerente puede anular ventas."));
        verifyNoInteractions(ventas);
    }

    @Test
    void gerenteConsultaVentasPaginadasDeSuSucursal() throws Exception {
        var usuario = conSesion(Rol.GERENTE);
        when(ventas.consultar(usuario, 10L, java.time.LocalDate.of(2026, 12, 26), Estado.ANULADA, 1, 20))
                .thenReturn(new Pagina<>(List.of(new DatosVenta(10L, LocalDateTime.of(2026, 12, 26, 10, 0),
                        "Cajero", new BigDecimal("30.00"), Estado.ANULADA, null)), 1, 1, 1, 20));

        mockMvc.perform(get("/ventas").header("Authorization", TOKEN).param("id", "10")
                .param("fecha", "2026-12-26").param("estado", "ANULADA").param("pagina", "1")
                .param("tamanio", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].id").value(10))
                .andExpect(jsonPath("$.contenido[0].estado").value("ANULADA"));
    }

    @Test
    void cajeroNoPuedeConsultarVentasDeGerente() throws Exception {
        conSesion(Rol.CAJERO);

        mockMvc.perform(get("/ventas").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());
        verifyNoInteractions(ventas);
    }

    @Test
    void motivoInvalido_seRechazaAntesDeLlamarAlServicio() throws Exception {
        conSesion(Rol.GERENTE);

        mockMvc.perform(post("/ventas/10/anulacion").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").exists());
        verifyNoInteractions(ventas);
    }

    @Test
    void ventaInexistenteDevuelve404() throws Exception {
        var usuario = conSesion(Rol.GERENTE);
        when(ventas.anular(404L, new SolicitudAnulacion("Motivo"), usuario))
                .thenThrow(new NoEncontradoException("La venta no existe."));

        mockMvc.perform(post("/ventas/404/anulacion").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Motivo\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La venta no existe."));
    }

    @Test
    void ventaPreviamenteAnuladaDevuelve409() throws Exception {
        var usuario = conSesion(Rol.GERENTE);
        when(ventas.anular(10L, new SolicitudAnulacion("Motivo"), usuario))
                .thenThrow(new VentaYaAnuladaException());

        mockMvc.perform(post("/ventas/10/anulacion").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Motivo\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La venta ya está anulada."));
    }

    @Test
    void anularSinSesion_devuelve401() throws Exception {
        mockMvc.perform(post("/ventas/10/anulacion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"Motivo\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(ventas);
    }

    private org.springframework.test.web.servlet.ResultActions confirmar(String contenido) throws Exception {
        return mockMvc.perform(post("/ventas").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
