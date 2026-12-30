package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

import com.farmared.dominio.excepcion.EstadoTrasladoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.RechazoTraslado;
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

    @Test
    void gerente_consultaApruebaYRechaza() throws Exception {
        // Dado un gerente con sesión
        UsuarioActual gerente = conSesion(Rol.GERENTE);

        // Cuando consulta, aprueba y rechaza, entonces responde 200 y lo recibe el servicio con su usuario
        mockMvc.perform(get("/traslados/solicitudes").header("Authorization", TOKEN)).andExpect(status().isOk());
        aprobar().andExpect(status().isOk());
        rechazar("""
                {"motivo": "Lo necesitamos aquí"}""").andExpect(status().isOk());

        verify(traslados).consultarSolicitudes(gerente, 0, 10);
        verify(traslados).aprobar(7L, gerente);
        verify(traslados).rechazar(7L, new RechazoTraslado("Lo necesitamos aquí"), gerente);
    }

    @Test
    void gerente_consultaSusSolicitudes() throws Exception {
        // Dado un gerente con sesión
        UsuarioActual gerente = conSesion(Rol.GERENTE);

        // Cuando consulta sus solicitudes
        mockMvc.perform(get("/traslados/mis-solicitudes").header("Authorization", TOKEN))
                .andExpect(status().isOk());

        // Entonces el servicio recibe la sucursal del gerente
        verify(traslados).consultarMisSolicitudes(gerente, 0, 10);
    }

    // HU-24 C1
    @Test
    void bodeguero_consultaYMarcaComoEnviado() throws Exception {
        // Dado un bodeguero con sesión
        UsuarioActual bodeguero = conSesion(Rol.BODEGUERO);

        // Cuando consulta los traslados aprobados y marca uno como enviado
        mockMvc.perform(get("/traslados/envios").header("Authorization", TOKEN)).andExpect(status().isOk());
        mockMvc.perform(patch("/traslados/7/envio").header("Authorization", TOKEN)).andExpect(status().isOk());

        // Entonces las operaciones llegan al servicio con su usuario
        verify(traslados).consultarEnvios(bodeguero, 0, 10);
        verify(traslados).enviar(7L, bodeguero);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "BODEGUERO", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarNiEnviar(Rol rol) throws Exception {
        // Dado un usuario que no es bodeguero
        conSesion(rol);

        // Cuando intenta consultar o marcar un envío
        mockMvc.perform(get("/traslados/envios").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/traslados/7/envio").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        // Entonces no se modifica nada
        verifyNoInteractions(traslados);
    }

    // HU-24 C2
    @Test
    void trasladoSolicitado_noPuedeMarcarseComoEnviado() throws Exception {
        // Dado un bodeguero y un traslado que todavía está solicitado
        conSesion(Rol.BODEGUERO);
        when(traslados.enviar(any(), any()))
                .thenThrow(new EstadoTrasladoInvalidoException("Solo se puede enviar un traslado aprobado."));

        // Cuando intenta enviarlo, entonces responde conflicto
        mockMvc.perform(patch("/traslados/7/envio").header("Authorization", TOKEN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_TRASLADO_INVALIDO"));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarAprobarNiRechazar(Rol rol) throws Exception {
        // Dado un usuario que no es gerente
        conSesion(rol);

        // Cuando consulta, aprueba o rechaza, entonces responde 403 y no cambia nada
        mockMvc.perform(get("/traslados/solicitudes").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());
        aprobar().andExpect(status().isForbidden());
        rechazar("""
                {"motivo": "No"}""").andExpect(status().isForbidden());

        verifyNoInteractions(traslados);
    }

    @Test
    void rechazoSinMotivoODemasiadoLargo_indicaElCampo() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando rechaza con un motivo en blanco o de 251 caracteres, entonces responde 400
        rechazar("""
                {"motivo": "  "}""").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").value("Escribe el motivo del rechazo."));
        rechazar("{\"motivo\": \"" + "a".repeat(251) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").value("Usa 250 caracteres o menos."));

        verifyNoInteractions(traslados);
    }

    @Test
    void trasladoQueYaNoEstaSolicitado_responde409() throws Exception {
        // Dado un traslado que ya fue enviado
        conSesion(Rol.GERENTE);
        when(traslados.aprobar(any(), any())).thenThrow(new EstadoTrasladoInvalidoException("Ya fue enviado."));

        // Cuando se aprueba, entonces responde 409 con el código del error
        aprobar().andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_TRASLADO_INVALIDO"));
    }

    // HU-25
    @Test
    void bodeguero_consultaYRecibe() throws Exception {
        // Dado un bodeguero con sesión
        UsuarioActual bodeguero = conSesion(Rol.BODEGUERO);

        // Cuando consulta los traslados que llegan y confirma uno
        mockMvc.perform(get("/traslados/recepciones").header("Authorization", TOKEN)).andExpect(status().isOk());
        mockMvc.perform(patch("/traslados/7/recepcion").header("Authorization", TOKEN)).andExpect(status().isOk());

        // Entonces las operaciones llegan al servicio con su usuario
        verify(traslados).consultarRecepciones(bodeguero, 0, 10);
        verify(traslados).recibir(7L, bodeguero);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "BODEGUERO", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarRecepcionesNiRecibir(Rol rol) throws Exception {
        // Dado un usuario que no es bodeguero
        conSesion(rol);

        // Cuando consulta o recibe, entonces responde 403 y no cambia nada
        mockMvc.perform(get("/traslados/recepciones").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/traslados/7/recepcion").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(traslados);
    }

    private ResultActions aprobar() throws Exception {
        return mockMvc.perform(patch("/traslados/7/aprobacion").header("Authorization", TOKEN));
    }

    private ResultActions rechazar(String contenido) throws Exception {
        return mockMvc.perform(patch("/traslados/7/rechazo").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }

    private ResultActions solicitar(String contenido) throws Exception {
        return mockMvc.perform(post("/traslados").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
