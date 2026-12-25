package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@WebMvcTest(TrasladoController.class)
class TrasladoControllerTest extends PruebaDeControlador {

    private static final String TRASLADO = """
            {"origenId": 2, "productoId": 3, "cantidad": 20}""";

    @MockitoBean
    private TrasladoService traslados;

    @Test
    void gerente_solicitaUnTraslado() throws Exception {
        // Dado un gerente con sesión
        UsuarioActual gerente = conSesion(Rol.GERENTE);

        // Cuando solicita un traslado, entonces responde 201 y lo recibe el servicio con su usuario
        solicitar(TRASLADO).andExpect(status().isCreated());

        verify(traslados).solicitar(new SolicitudTraslado(2L, 3L, BigDecimal.valueOf(20)), gerente);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeSolicitarUnTraslado(Rol rol) throws Exception {
        // Dado un usuario que no es gerente
        conSesion(rol);

        // Cuando solicita un traslado, entonces responde 403 y no se guarda nada
        solicitar(TRASLADO).andExpect(status().isForbidden());

        verifyNoInteractions(traslados);
    }

    @Test
    void trasladoSinDatos_indicaTodosLosCamposQueFaltan() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando solicita un traslado sin datos, entonces responde 400 con los tres campos
        solicitar("{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.length()").value(3));

        verifyNoInteractions(traslados);
    }

    @Test
    void cantidadConDecimales_esRechazada() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando solicita dos unidades y media, entonces responde 400 y no se redondea la cantidad
        solicitar("""
                {"origenId": 2, "productoId": 3, "cantidad": 2.5}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cantidad").value("Escribe un número entero de hasta 9 dígitos."));

        verifyNoInteractions(traslados);
    }

    @Test
    void existenciaInsuficiente_responde409ConElMensaje() throws Exception {
        // Dado que el origen no tiene suficientes unidades
        conSesion(Rol.GERENTE);
        when(traslados.solicitar(any(), any()))
                .thenThrow(new ExistenciaInsuficienteException("Amoxicilina", "Norte", 10));

        // Cuando se solicita el traslado, entonces responde 409 e indica la existencia
        solicitar(TRASLADO).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EXISTENCIA_INSUFICIENTE"))
                .andExpect(jsonPath("$.mensaje").value("Existencia insuficiente de Amoxicilina en la sucursal Norte."
                        + " Unidades disponibles: 10."));
    }

    private ResultActions solicitar(String contenido) throws Exception {
        return mockMvc.perform(post("/traslados").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
